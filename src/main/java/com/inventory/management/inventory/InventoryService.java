package com.inventory.management.inventory;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.business.BusinessMembership;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.BadRequestException;
import com.inventory.management.common.exception.ConflictException;
import com.inventory.management.common.exception.ForbiddenException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.common.unit.UnitConverter;
import com.inventory.management.common.web.DateRange;
import com.inventory.management.inventory.dto.CreateInventoryRequest;
import com.inventory.management.inventory.dto.InventoryResponse;
import com.inventory.management.inventory.dto.StockChangeRequest;
import com.inventory.management.inventory.dto.StockMovementResponse;
import com.inventory.management.inventory.dto.UpdateThresholdRequest;
import com.inventory.management.product.Product;
import com.inventory.management.product.ProductRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static com.inventory.management.inventory.StockMovementRepository.createdBetween;
import static com.inventory.management.inventory.StockMovementRepository.ofBusiness;
import static com.inventory.management.inventory.StockMovementRepository.ofInventory;
import static com.inventory.management.inventory.StockMovementRepository.ofType;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final InventoryLocker locker;
    private final StockLedger ledger;
    private final BusinessAccessService access;
    private final InventoryMapper mapper;
    private final Clock clock;

    public InventoryService(InventoryRepository inventoryRepository, StockMovementRepository movementRepository,
                            ProductRepository productRepository, InventoryLocker locker, StockLedger ledger,
                            BusinessAccessService access, InventoryMapper mapper, Clock clock) {
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.productRepository = productRepository;
        this.locker = locker;
        this.ledger = ledger;
        this.access = access;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public InventoryResponse create(Long businessId, Long userId, CreateInventoryRequest request) {
        access.requireManager(businessId, userId);
        Product product = productRepository.findByIdAndBusinessId(request.productId(), businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", request.productId()));
        if (inventoryRepository.existsByBusinessIdAndProductId(businessId, product.getId())) {
            throw new ConflictException("Inventory for product '" + product.getName() + "' already exists");
        }
        MeasurementUnit unit = request.unit() != null ? request.unit() : product.getBaseUnit();
        BigDecimal threshold = UnitConverter.convert(request.minimumStockThreshold(), unit, product.getBaseUnit());
        BigDecimal initial = UnitConverter.convert(request.initialQuantity(), unit, product.getBaseUnit());

        Inventory inventory = inventoryRepository.saveAndFlush(new Inventory(businessId, product, threshold));
        if (initial.signum() > 0) {
            ledger.apply(inventory, initial, MovementType.INITIAL_STOCK, null, userId, "Initial stock");
        } else {
            ledger.reevaluateAlertState(inventory);
        }
        return mapper.toResponse(inventory);
    }

    /**
     * Increases stock (purchase, return or positive manual adjustment). Manual adjustments are
     * restricted to managers; purchases and returns can be recorded by any member.
     */
    @Transactional
    public StockMovementResponse addStock(Long businessId, Long inventoryId, Long userId, StockChangeRequest request) {
        return change(businessId, inventoryId, userId, request, MovementType.STOCK_IN, 1);
    }

    /**
     * Decreases stock (waste or negative manual adjustment). Fails without side effects if stock
     * would become negative.
     */
    @Transactional
    public StockMovementResponse removeStock(Long businessId, Long inventoryId, Long userId, StockChangeRequest request) {
        return change(businessId, inventoryId, userId, request, MovementType.STOCK_OUT, -1);
    }

    private StockMovementResponse change(Long businessId, Long inventoryId, Long userId, StockChangeRequest request,
                                         Set<MovementType> allowed, int sign) {
        BusinessMembership membership = access.requireMember(businessId, userId);
        if (!allowed.contains(request.movementType())) {
            throw new BadRequestException("Movement type " + request.movementType() + " is not allowed here; allowed: "
                    + allowed);
        }
        if (request.movementType() == MovementType.MANUAL_ADJUSTMENT && !membership.isManager()) {
            throw new ForbiddenException("Manual adjustments require the MANAGER role");
        }
        Inventory inventory = locker.lock(businessId, inventoryId);
        MeasurementUnit unit = request.unit() != null ? request.unit() : inventory.getUnit();
        BigDecimal quantity = UnitConverter.convert(request.quantity(), unit, inventory.getUnit());
        StockMovement movement = ledger.apply(inventory, sign > 0 ? quantity : quantity.negate(),
                request.movementType(), null, userId, request.note());
        return mapper.toResponse(movement);
    }

    @Transactional
    public InventoryResponse updateThreshold(Long businessId, Long inventoryId, Long userId,
                                             UpdateThresholdRequest request) {
        access.requireManager(businessId, userId);
        Inventory inventory = locker.lock(businessId, inventoryId);
        MeasurementUnit unit = request.unit() != null ? request.unit() : inventory.getUnit();
        inventory.setMinimumStockThreshold(UnitConverter.convert(request.minimumStockThreshold(), unit,
                inventory.getUnit()));
        ledger.reevaluateAlertState(inventory);
        inventoryRepository.flush();
        return mapper.toResponse(inventory);
    }

    @Transactional(readOnly = true)
    public InventoryResponse get(Long businessId, Long inventoryId, Long userId) {
        access.requireMember(businessId, userId);
        return inventoryRepository.findDetailed(inventoryId, businessId)
                .map(mapper::toResponse)
                .orElseThrow(() -> ResourceNotFoundException.of("Inventory item", inventoryId));
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryResponse> list(Long businessId, Long userId, Pageable pageable) {
        access.requireMember(businessId, userId);
        return PageResponse.of(inventoryRepository.findPageByBusinessId(businessId, pageable), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> lowStock(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        return inventoryRepository.findAtOrBelowThreshold(businessId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<StockMovementResponse> movements(Long businessId, Long userId, Long inventoryId,
                                                         MovementType type, LocalDate from, LocalDate to,
                                                         Pageable pageable) {
        DateRange range = DateRange.of(from, to, access.requireMember(businessId, userId).getBusiness().zoneId(), clock);
        if (inventoryId != null && inventoryRepository.findByIdAndBusinessId(inventoryId, businessId).isEmpty()) {
            throw ResourceNotFoundException.of("Inventory item", inventoryId);
        }
        var spec = ofBusiness(businessId).and(ofInventory(inventoryId)).and(ofType(type))
                .and(createdBetween(range.from(), range.toExclusive()));
        return PageResponse.of(movementRepository.findAll(spec, pageable), mapper::toResponse);
    }
}

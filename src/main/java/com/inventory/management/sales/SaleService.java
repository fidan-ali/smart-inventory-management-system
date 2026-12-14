package com.inventory.management.sales;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.BusinessRuleException;
import com.inventory.management.common.exception.InsufficientStockException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.common.web.DateRange;
import com.inventory.management.inventory.Inventory;
import com.inventory.management.inventory.InventoryLocker;
import com.inventory.management.inventory.MovementType;
import com.inventory.management.inventory.StockLedger;
import com.inventory.management.inventory.StockMovement;
import com.inventory.management.inventory.StockMovementRepository;
import com.inventory.management.recipe.Recipe;
import com.inventory.management.recipe.RecipeItem;
import com.inventory.management.recipe.RecipeRepository;
import com.inventory.management.recipe.RecipeRequirementCalculator;
import com.inventory.management.sales.dto.CreateSaleRequest;
import com.inventory.management.sales.dto.SaleLineRequest;
import com.inventory.management.sales.dto.SaleResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Records sales and deducts recipe ingredients from inventory.
 * <p>
 * The whole operation runs in one transaction: either the sale, every ingredient deduction and
 * every stock movement are committed together, or nothing is. Inventory rows are locked with
 * {@code SELECT ... FOR UPDATE} in ascending id order before availability is checked, so
 * concurrent sales of the same ingredients are serialized and can never oversell.
 */
@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final RecipeRepository recipeRepository;
    private final StockMovementRepository movementRepository;
    private final InventoryLocker locker;
    private final StockLedger ledger;
    private final BusinessAccessService access;
    private final SaleMapper mapper;
    private final Clock clock;

    public SaleService(SaleRepository saleRepository, RecipeRepository recipeRepository,
                       StockMovementRepository movementRepository, InventoryLocker locker, StockLedger ledger,
                       BusinessAccessService access, SaleMapper mapper, Clock clock) {
        this.saleRepository = saleRepository;
        this.recipeRepository = recipeRepository;
        this.movementRepository = movementRepository;
        this.locker = locker;
        this.ledger = ledger;
        this.access = access;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public SaleResponse recordSale(Long businessId, Long userId, CreateSaleRequest request) {
        access.requireMember(businessId, userId);

        // 1-2. validate recipes and quantities (duplicate lines for the same recipe are merged)
        Map<Long, Integer> portionsByRecipeId = request.items().stream().collect(Collectors.toMap(
                SaleLineRequest::recipeId, SaleLineRequest::quantity, Integer::sum, LinkedHashMap::new));
        Map<Long, Recipe> recipes = recipeRepository.findAllWithItems(businessId, portionsByRecipeId.keySet())
                .stream().collect(Collectors.toMap(Recipe::getId, Function.identity()));
        Map<Recipe, Integer> portions = new LinkedHashMap<>();
        portionsByRecipeId.forEach((recipeId, quantity) -> {
            Recipe recipe = recipes.get(recipeId);
            if (recipe == null) {
                throw ResourceNotFoundException.of("Recipe", recipeId);
            }
            if (!recipe.isActive()) {
                throw new BusinessRuleException("Recipe '" + recipe.getName() + "' is inactive and cannot be sold");
            }
            if (recipe.getItems().isEmpty()) {
                throw new BusinessRuleException("Recipe '" + recipe.getName() + "' has no ingredients");
            }
            portions.put(recipe, quantity);
        });

        // 3. lock every ingredient row (ordered) and read its latest committed quantity
        List<Long> inventoryIds = portions.keySet().stream()
                .flatMap(recipe -> recipe.getItems().stream())
                .map(RecipeItem::getInventory)
                .map(Inventory::getId)
                .distinct()
                .toList();
        Map<Long, Inventory> locked = locker.lock(businessId, inventoryIds);

        // 4. compute requirements and verify availability of ALL ingredients before changing anything
        Map<Long, BigDecimal> required = RecipeRequirementCalculator.requiredQuantities(portions);
        List<InsufficientStockException.Shortage> shortages = new ArrayList<>();
        required.forEach((inventoryId, quantity) -> {
            Inventory inventory = locked.get(inventoryId);
            if (inventory.getCurrentQuantity().compareTo(quantity) < 0) {
                shortages.add(new InsufficientStockException.Shortage(inventoryId, inventory.getProduct().getName(),
                        quantity, inventory.getCurrentQuantity(), inventory.getUnit()));
            }
        });
        if (!shortages.isEmpty()) {
            throw new InsufficientStockException(shortages);
        }

        // 5-6. create the sale record
        Sale sale = new Sale(businessId, userId, request.note());
        portions.forEach((recipe, quantity) -> sale.addItem(new SaleItem(recipe, quantity)));
        sale.setTotalAmount(sale.getItems().stream().map(SaleItem::getLineTotal).filter(Objects::nonNull)
                .reduce(BigDecimal::add).orElse(null));
        saleRepository.saveAndFlush(sale);

        // 7-8. deduct ingredients, record SALE movements and evaluate thresholds
        List<StockMovement> movements = new ArrayList<>();
        required.forEach((inventoryId, quantity) -> movements.add(
                ledger.apply(locked.get(inventoryId), quantity.negate(), MovementType.SALE, sale.getId(), userId,
                        null)));
        return mapper.toResponse(sale, movements);
    }

    @Transactional(readOnly = true)
    public SaleResponse get(Long businessId, Long saleId, Long userId) {
        access.requireMember(businessId, userId);
        Sale sale = saleRepository.findWithItemsByIdAndBusinessId(saleId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Sale", saleId));
        return mapper.toResponse(sale, movementRepository.findAllByReferenceIdAndMovementType(saleId, MovementType.SALE));
    }

    @Transactional(readOnly = true)
    public PageResponse<SaleResponse> list(Long businessId, Long userId, LocalDate from, LocalDate to,
                                           Pageable pageable) {
        DateRange range = DateRange.of(from, to, access.requireMember(businessId, userId).getBusiness().zoneId(), clock);
        return PageResponse.of(saleRepository.findPage(businessId, range.from(), range.toExclusive(), pageable),
                sale -> mapper.toResponse(sale, null));
    }
}

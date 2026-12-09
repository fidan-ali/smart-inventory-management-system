package com.inventory.management.reporting;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.common.web.DateRange;
import com.inventory.management.inventory.Inventory;
import com.inventory.management.inventory.InventoryMapper;
import com.inventory.management.inventory.InventoryRepository;
import com.inventory.management.inventory.InventoryService;
import com.inventory.management.inventory.MovementType;
import com.inventory.management.inventory.dto.InventoryResponse;
import com.inventory.management.inventory.dto.StockMovementResponse;
import com.inventory.management.reporting.dto.ConsumptionEntry;
import com.inventory.management.reporting.dto.DailyConsumption;
import com.inventory.management.reporting.dto.InventoryOverviewResponse;
import com.inventory.management.reporting.dto.ProductConsumptionResponse;
import com.inventory.management.reporting.dto.SalesSummaryResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final int MAX_TOP = 100;

    private final ReportRepository reportRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;
    private final BusinessAccessService access;
    private final InventoryMapper inventoryMapper;

    public ReportService(ReportRepository reportRepository, InventoryRepository inventoryRepository,
                         InventoryService inventoryService, BusinessAccessService access,
                         InventoryMapper inventoryMapper) {
        this.reportRepository = reportRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryService = inventoryService;
        this.access = access;
        this.inventoryMapper = inventoryMapper;
    }

    public InventoryOverviewResponse overview(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        List<InventoryResponse> items = inventoryRepository.findAllDetailedByBusinessId(businessId).stream()
                .map(inventoryMapper::toResponse).toList();
        long total = inventoryRepository.countByBusinessId(businessId);
        long out = inventoryRepository.countOut(businessId);
        long low = inventoryRepository.countLow(businessId);
        return new InventoryOverviewResponse(total, total - out - low, low, out, items);
    }

    public List<InventoryResponse> outOfStock(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        return inventoryRepository.findOutOfStock(businessId).stream().map(inventoryMapper::toResponse).toList();
    }

    public List<ConsumptionEntry> mostConsumed(Long businessId, Long userId, DateRange range, int limit) {
        access.requireMember(businessId, userId);
        Pageable top = PageRequest.of(0, Math.max(1, Math.min(limit, MAX_TOP)));
        return reportRepository.mostConsumed(businessId, range.from(), range.toExclusive(), top);
    }

    public ProductConsumptionResponse consumption(Long businessId, Long userId, Long inventoryId, DateRange range) {
        access.requireMember(businessId, userId);
        Inventory inventory = inventoryRepository.findDetailed(inventoryId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Inventory item", inventoryId));
        List<DailyConsumption> daily = reportRepository
                .dailyConsumption(businessId, inventoryId, range.from(), range.toExclusive()).stream()
                .map(d -> new DailyConsumption(d.getDay(), d.getTotal())).toList();
        BigDecimal total = daily.stream().map(DailyConsumption::consumed).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ProductConsumptionResponse(inventoryId, inventory.getProduct().getName(), inventory.getUnit(),
                range.from().atZone(ZoneOffset.UTC).toLocalDate(),
                range.toExclusive().minusSeconds(1).atZone(ZoneOffset.UTC).toLocalDate(), total, daily);
    }

    public SalesSummaryResponse salesSummary(Long businessId, Long userId, DateRange range) {
        access.requireMember(businessId, userId);
        var daily = reportRepository.dailySales(businessId, range.from(), range.toExclusive()).stream()
                .map(d -> new SalesSummaryResponse.DailySales(d.getDay(), d.getSalesCount(), d.getRevenue())).toList();
        long count = daily.stream().mapToLong(SalesSummaryResponse.DailySales::salesCount).sum();
        BigDecimal revenue = daily.stream().map(SalesSummaryResponse.DailySales::revenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new SalesSummaryResponse(range.from().atZone(ZoneOffset.UTC).toLocalDate(),
                range.toExclusive().minusSeconds(1).atZone(ZoneOffset.UTC).toLocalDate(), count,
                reportRepository.itemsSold(businessId, range.from(), range.toExclusive()), revenue, daily);
    }

    public PageResponse<StockMovementResponse> stockMovements(Long businessId, Long userId, MovementType type,
                                                              DateRange range, Pageable pageable) {
        return inventoryService.movements(businessId, userId, null, type, range, pageable);
    }
}

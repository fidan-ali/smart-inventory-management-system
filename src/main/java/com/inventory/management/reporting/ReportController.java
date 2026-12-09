package com.inventory.management.reporting;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.web.DateRange;
import com.inventory.management.inventory.MovementType;
import com.inventory.management.inventory.dto.InventoryResponse;
import com.inventory.management.inventory.dto.StockMovementResponse;
import com.inventory.management.reporting.dto.ConsumptionEntry;
import com.inventory.management.reporting.dto.InventoryOverviewResponse;
import com.inventory.management.reporting.dto.ProductConsumptionResponse;
import com.inventory.management.reporting.dto.SalesSummaryResponse;
import com.inventory.management.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Date parameters are inclusive UTC calendar days; without them the last 30 days are used.
 * Detailed sales history lives at {@code GET /sales}.
 */
@RestController
@RequestMapping("/api/v1/businesses/{businessId}/reports")
@Tag(name = "Reports")
public class ReportController {

    private final ReportService reportService;
    private final Clock clock;

    public ReportController(ReportService reportService, Clock clock) {
        this.reportService = reportService;
        this.clock = clock;
    }

    @GetMapping("/inventory-overview")
    @Operation(summary = "Current inventory with in-stock / low / out-of-stock counts")
    public InventoryOverviewResponse overview(@AuthenticationPrincipal AuthenticatedUser user,
                                              @PathVariable Long businessId) {
        return reportService.overview(businessId, user.id());
    }

    @GetMapping("/out-of-stock")
    public List<InventoryResponse> outOfStock(@AuthenticationPrincipal AuthenticatedUser user,
                                              @PathVariable Long businessId) {
        return reportService.outOfStock(businessId, user.id());
    }

    @GetMapping("/most-consumed")
    @Operation(summary = "Products most consumed by sales in a date range")
    public List<ConsumptionEntry> mostConsumed(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return reportService.mostConsumed(businessId, user.id(), DateRange.of(from, to, clock), limit);
    }

    @GetMapping("/consumption/{inventoryId}")
    @Operation(summary = "Daily consumption of one product over a date range")
    public ProductConsumptionResponse consumption(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
            @PathVariable Long inventoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.consumption(businessId, user.id(), inventoryId, DateRange.of(from, to, clock));
    }

    @GetMapping("/sales-summary")
    @Operation(summary = "Sales count, items sold and revenue per day")
    public SalesSummaryResponse salesSummary(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.salesSummary(businessId, user.id(), DateRange.of(from, to, clock));
    }

    @GetMapping("/stock-movements")
    @Operation(summary = "Stock movement history across all products")
    public PageResponse<StockMovementResponse> stockMovements(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return reportService.stockMovements(businessId, user.id(), type, DateRange.of(from, to, clock), pageable);
    }
}

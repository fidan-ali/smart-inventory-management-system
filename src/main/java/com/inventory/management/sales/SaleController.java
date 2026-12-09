package com.inventory.management.sales;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.web.DateRange;
import com.inventory.management.sales.dto.CreateSaleRequest;
import com.inventory.management.sales.dto.SaleResponse;
import com.inventory.management.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/sales")
@Tag(name = "Sales")
public class SaleController {

    private final SaleService saleService;
    private final Clock clock;

    public SaleController(SaleService saleService, Clock clock) {
        this.saleService = saleService;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record a sale and atomically deduct recipe ingredients from inventory",
            description = "Fails with 409 INSUFFICIENT_STOCK (listing every shortage) without changing any stock "
                    + "if any ingredient is unavailable.")
    public SaleResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                               @Valid @RequestBody CreateSaleRequest request) {
        return saleService.recordSale(businessId, user.id(), request);
    }

    @GetMapping
    @Operation(summary = "Sales history for a date range (defaults to the last 30 days)")
    public PageResponse<SaleResponse> list(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return saleService.list(businessId, user.id(), DateRange.of(from, to, clock), pageable);
    }

    @GetMapping("/{saleId}")
    @Operation(summary = "Sale details including ingredient deductions")
    public SaleResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                            @PathVariable Long saleId) {
        return saleService.get(businessId, saleId, user.id());
    }
}

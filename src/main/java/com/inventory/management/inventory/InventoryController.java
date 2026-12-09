package com.inventory.management.inventory;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.web.DateRange;
import com.inventory.management.inventory.dto.CreateInventoryRequest;
import com.inventory.management.inventory.dto.InventoryResponse;
import com.inventory.management.inventory.dto.StockChangeRequest;
import com.inventory.management.inventory.dto.StockMovementResponse;
import com.inventory.management.inventory.dto.UpdateThresholdRequest;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/inventory")
@Tag(name = "Inventory")
public class InventoryController {

    private final InventoryService inventoryService;
    private final Clock clock;

    public InventoryController(InventoryService inventoryService, Clock clock) {
        this.inventoryService = inventoryService;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Start tracking stock for a product (MANAGER)")
    public InventoryResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                    @Valid @RequestBody CreateInventoryRequest request) {
        return inventoryService.create(businessId, user.id(), request);
    }

    @GetMapping
    @Operation(summary = "List current stock")
    public PageResponse<InventoryResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                                @PathVariable Long businessId,
                                                @ParameterObject @PageableDefault(size = 20, sort = "product.name",
                                                        direction = Sort.Direction.ASC) Pageable pageable) {
        return inventoryService.list(businessId, user.id(), pageable);
    }

    @GetMapping("/low-stock")
    @Operation(summary = "List items at or below their minimum threshold (including out of stock)")
    public List<InventoryResponse> lowStock(@AuthenticationPrincipal AuthenticatedUser user,
                                            @PathVariable Long businessId) {
        return inventoryService.lowStock(businessId, user.id());
    }

    @GetMapping("/{inventoryId}")
    public InventoryResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                 @PathVariable Long inventoryId) {
        return inventoryService.get(businessId, inventoryId, user.id());
    }

    @PostMapping("/{inventoryId}/stock-in")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add stock (PURCHASE, RETURN, or MANUAL_ADJUSTMENT for managers)")
    public StockMovementResponse stockIn(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                         @PathVariable Long inventoryId, @Valid @RequestBody StockChangeRequest request) {
        return inventoryService.addStock(businessId, inventoryId, user.id(), request);
    }

    @PostMapping("/{inventoryId}/stock-out")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Remove stock (WASTE, or MANUAL_ADJUSTMENT for managers)")
    public StockMovementResponse stockOut(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                          @PathVariable Long inventoryId, @Valid @RequestBody StockChangeRequest request) {
        return inventoryService.removeStock(businessId, inventoryId, user.id(), request);
    }

    @PutMapping("/{inventoryId}/threshold")
    @Operation(summary = "Configure the minimum stock threshold (MANAGER)")
    public InventoryResponse updateThreshold(@AuthenticationPrincipal AuthenticatedUser user,
                                             @PathVariable Long businessId, @PathVariable Long inventoryId,
                                             @Valid @RequestBody UpdateThresholdRequest request) {
        return inventoryService.updateThreshold(businessId, inventoryId, user.id(), request);
    }

    @GetMapping("/{inventoryId}/movements")
    @Operation(summary = "Stock movement history for one item")
    public PageResponse<StockMovementResponse> movements(
            @AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
            @PathVariable Long inventoryId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return inventoryService.movements(businessId, user.id(), inventoryId, type, DateRange.of(from, to, clock),
                pageable);
    }
}

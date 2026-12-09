package com.inventory.management.supplier;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.security.AuthenticatedUser;
import com.inventory.management.supplier.dto.SupplierRequest;
import com.inventory.management.supplier.dto.SupplierResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}")
@Tag(name = "Suppliers")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a supplier (MANAGER)")
    public SupplierResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                   @Valid @RequestBody SupplierRequest request) {
        return supplierService.create(businessId, user.id(), request);
    }

    @GetMapping("/suppliers")
    public PageResponse<SupplierResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                               @PathVariable Long businessId,
                                               @ParameterObject @PageableDefault(size = 20, sort = "name",
                                                       direction = Sort.Direction.ASC) Pageable pageable) {
        return supplierService.list(businessId, user.id(), pageable);
    }

    @GetMapping("/suppliers/{supplierId}")
    public SupplierResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                @PathVariable Long supplierId) {
        return supplierService.get(businessId, supplierId, user.id());
    }

    @PutMapping("/suppliers/{supplierId}")
    @Operation(summary = "Update a supplier (MANAGER)")
    public SupplierResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                   @PathVariable Long supplierId, @Valid @RequestBody SupplierRequest request) {
        return supplierService.update(businessId, supplierId, user.id(), request);
    }

    @DeleteMapping("/suppliers/{supplierId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a supplier (MANAGER)")
    public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                       @PathVariable Long supplierId) {
        supplierService.delete(businessId, supplierId, user.id());
    }

    @PutMapping("/suppliers/{supplierId}/products/{productId}")
    @Operation(summary = "Associate a product with a supplier (MANAGER)")
    public SupplierResponse linkProduct(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                        @PathVariable Long supplierId, @PathVariable Long productId) {
        return supplierService.linkProduct(businessId, supplierId, productId, user.id());
    }

    @DeleteMapping("/suppliers/{supplierId}/products/{productId}")
    @Operation(summary = "Remove a product association (MANAGER)")
    public SupplierResponse unlinkProduct(@AuthenticationPrincipal AuthenticatedUser user,
                                          @PathVariable Long businessId, @PathVariable Long supplierId,
                                          @PathVariable Long productId) {
        return supplierService.unlinkProduct(businessId, supplierId, productId, user.id());
    }

    @GetMapping("/products/{productId}/suppliers")
    @Operation(summary = "List suppliers of a product")
    public List<SupplierResponse> forProduct(@AuthenticationPrincipal AuthenticatedUser user,
                                             @PathVariable Long businessId, @PathVariable Long productId) {
        return supplierService.suppliersOfProduct(businessId, productId, user.id());
    }
}

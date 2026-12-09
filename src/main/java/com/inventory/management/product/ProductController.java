package com.inventory.management.product;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.product.dto.CreateProductRequest;
import com.inventory.management.product.dto.ProductResponse;
import com.inventory.management.product.dto.UpdateProductRequest;
import com.inventory.management.security.AuthenticatedUser;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/products")
@Tag(name = "Products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a product (MANAGER)")
    public ProductResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                  @Valid @RequestBody CreateProductRequest request) {
        return productService.create(businessId, user.id(), request);
    }

    @GetMapping
    @Operation(summary = "List products, optionally filtered by name and category")
    public PageResponse<ProductResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                              @PathVariable Long businessId,
                                              @RequestParam(required = false) String search,
                                              @RequestParam(required = false) String category,
                                              @ParameterObject @PageableDefault(size = 20, sort = "name",
                                                      direction = Sort.Direction.ASC) Pageable pageable) {
        return productService.list(businessId, user.id(), search, category, pageable);
    }

    @GetMapping("/{productId}")
    public ProductResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                               @PathVariable Long productId) {
        return productService.get(businessId, productId, user.id());
    }

    @PutMapping("/{productId}")
    @Operation(summary = "Update a product (MANAGER)")
    public ProductResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                  @PathVariable Long productId, @Valid @RequestBody UpdateProductRequest request) {
        return productService.update(businessId, productId, user.id(), request);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a product that has never been stocked (MANAGER)")
    public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                       @PathVariable Long productId) {
        productService.delete(businessId, productId, user.id());
    }
}

package com.inventory.management.product;

import com.inventory.management.product.dto.ProductResponse;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(), product.getCategory(),
                product.getBaseUnit(), product.getCreatedAt(), product.getUpdatedAt());
    }
}

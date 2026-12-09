package com.inventory.management.supplier;

import com.inventory.management.product.Product;
import com.inventory.management.supplier.dto.SupplierResponse;
import org.springframework.stereotype.Component;

import java.util.Comparator;

@Component
public class SupplierMapper {

    public SupplierResponse toResponse(Supplier supplier) {
        return new SupplierResponse(supplier.getId(), supplier.getName(), supplier.getContactPerson(),
                supplier.getEmail(), supplier.getPhone(), supplier.getAddress(), supplier.getNotes(),
                supplier.getProducts().stream().sorted(Comparator.comparing(Product::getName))
                        .map(p -> new SupplierResponse.ProductRef(p.getId(), p.getName())).toList(),
                supplier.getCreatedAt(), supplier.getUpdatedAt());
    }
}

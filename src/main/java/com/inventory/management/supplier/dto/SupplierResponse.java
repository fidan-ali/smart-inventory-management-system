package com.inventory.management.supplier.dto;

import java.time.Instant;
import java.util.List;

public record SupplierResponse(Long id, String name, String contactPerson, String email, String phone, String address,
                               String notes, List<ProductRef> products, Instant createdAt, Instant updatedAt) {

    public record ProductRef(Long id, String name) {
    }
}

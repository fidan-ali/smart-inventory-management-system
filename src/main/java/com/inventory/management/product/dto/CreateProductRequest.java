package com.inventory.management.product.dto;

import com.inventory.management.common.unit.MeasurementUnit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateProductRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @Size(max = 100) String category,
        @NotNull MeasurementUnit baseUnit) {
}

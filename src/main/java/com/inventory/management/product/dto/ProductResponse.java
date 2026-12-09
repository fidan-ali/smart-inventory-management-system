package com.inventory.management.product.dto;

import com.inventory.management.common.unit.MeasurementUnit;

import java.time.Instant;

public record ProductResponse(Long id, String name, String description, String category, MeasurementUnit baseUnit,
                              Instant createdAt, Instant updatedAt) {
}

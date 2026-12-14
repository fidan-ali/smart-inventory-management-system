package com.inventory.management.inventory.dto;

import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.inventory.StockStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record InventoryResponse(
        Long id,
        Long productId,
        String productName,
        String category,
        BigDecimal currentQuantity,
        BigDecimal minimumStockThreshold,
        MeasurementUnit unit,
        StockStatus status,
        Instant trackedSince,
        Instant updatedAt) {
}

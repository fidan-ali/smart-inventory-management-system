package com.inventory.management.inventory.dto;

import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.inventory.MovementType;

import java.math.BigDecimal;
import java.time.Instant;

public record StockMovementResponse(
        Long id,
        Long inventoryId,
        String productName,
        MovementType movementType,
        BigDecimal quantity,
        BigDecimal previousQuantity,
        BigDecimal newQuantity,
        MeasurementUnit unit,
        Long referenceId,
        String note,
        boolean sample,
        Long createdBy,
        Instant createdAt) {
}

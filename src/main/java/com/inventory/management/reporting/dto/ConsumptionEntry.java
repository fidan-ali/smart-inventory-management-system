package com.inventory.management.reporting.dto;

import com.inventory.management.common.unit.MeasurementUnit;

import java.math.BigDecimal;

public record ConsumptionEntry(Long inventoryId, String productName, MeasurementUnit unit, BigDecimal totalConsumed,
                               long movementCount) {
}

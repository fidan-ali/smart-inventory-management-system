package com.inventory.management.sales.dto;

import com.inventory.management.common.unit.MeasurementUnit;

import java.math.BigDecimal;

public record IngredientDeductionResponse(Long inventoryId, String productName, BigDecimal deducted,
                                          BigDecimal remaining, MeasurementUnit unit) {
}

package com.inventory.management.recipe.dto;

import com.inventory.management.common.unit.MeasurementUnit;

import java.math.BigDecimal;

public record RecipeIngredientResponse(
        Long id,
        Long inventoryId,
        String productName,
        BigDecimal quantity,
        MeasurementUnit unit,
        BigDecimal quantityInStockUnit,
        MeasurementUnit stockUnit) {
}

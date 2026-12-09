package com.inventory.management.inventory.dto;

import com.inventory.management.common.unit.MeasurementUnit;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Quantities are interpreted in {@code unit}, which defaults to the product's base unit and must
 * be compatible with it.
 */
public record CreateInventoryRequest(
        @NotNull Long productId,
        @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 4) BigDecimal initialQuantity,
        @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 4) BigDecimal minimumStockThreshold,
        MeasurementUnit unit) {
}

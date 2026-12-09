package com.inventory.management.inventory.dto;

import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.inventory.MovementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record StockChangeRequest(
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 15, fraction = 4) BigDecimal quantity,
        MeasurementUnit unit,
        @NotNull MovementType movementType,
        @Size(max = 500) String note) {
}

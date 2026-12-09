package com.inventory.management.inventory.dto;

import com.inventory.management.common.unit.MeasurementUnit;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdateThresholdRequest(
        @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 4) BigDecimal minimumStockThreshold,
        MeasurementUnit unit) {
}

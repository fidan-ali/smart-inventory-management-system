package com.inventory.management.common.unit;

import com.inventory.management.common.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Exact, dimension-safe unit conversion based on {@link BigDecimal}.
 * <p>
 * Quantities are persisted with {@value #SCALE} decimal places. Conversions that would need more
 * precision than that are rejected instead of being silently rounded, so stock is never
 * deducted by an amount different from the one requested.
 */
public final class UnitConverter {

    public static final int SCALE = 4;

    private UnitConverter() {
    }

    public static BigDecimal convert(BigDecimal quantity, MeasurementUnit from, MeasurementUnit to) {
        if (quantity == null || from == null || to == null) {
            throw new IllegalArgumentException("Quantity and units are required for conversion");
        }
        requireCompatible(from, to);
        BigDecimal inSmallest = quantity.multiply(from.factorToSmallest());
        BigDecimal converted = inSmallest.divide(to.factorToSmallest());
        if (converted.stripTrailingZeros().scale() > SCALE) {
            throw new BusinessRuleException("Quantity " + format(quantity) + " " + from
                    + " cannot be represented in " + to + " with " + SCALE + " decimal places");
        }
        return converted.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    public static void requireCompatible(MeasurementUnit from, MeasurementUnit to) {
        if (!from.isCompatibleWith(to)) {
            throw new BusinessRuleException("Incompatible units: cannot convert " + from + " ("
                    + from.dimension() + ") to " + to + " (" + to.dimension() + ")");
        }
    }

    public static String format(BigDecimal quantity) {
        return quantity.stripTrailingZeros().toPlainString();
    }
}

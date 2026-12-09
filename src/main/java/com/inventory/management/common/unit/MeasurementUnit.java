package com.inventory.management.common.unit;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.math.BigDecimal;
import java.util.Arrays;

/**
 * Supported measurement units. Each unit belongs to a dimension and has an exact factor
 * relative to the dimension's smallest unit (g, ml, pcs).
 */
public enum MeasurementUnit {
    G("g", UnitDimension.MASS, BigDecimal.ONE),
    KG("kg", UnitDimension.MASS, BigDecimal.valueOf(1000)),
    ML("ml", UnitDimension.VOLUME, BigDecimal.ONE),
    L("L", UnitDimension.VOLUME, BigDecimal.valueOf(1000)),
    PCS("pcs", UnitDimension.COUNT, BigDecimal.ONE);

    private final String symbol;
    private final UnitDimension dimension;
    private final BigDecimal factorToSmallest;

    MeasurementUnit(String symbol, UnitDimension dimension, BigDecimal factorToSmallest) {
        this.symbol = symbol;
        this.dimension = dimension;
        this.factorToSmallest = factorToSmallest;
    }

    @JsonValue
    public String symbol() {
        return symbol;
    }

    public UnitDimension dimension() {
        return dimension;
    }

    BigDecimal factorToSmallest() {
        return factorToSmallest;
    }

    public boolean isCompatibleWith(MeasurementUnit other) {
        return other != null && dimension == other.dimension;
    }

    /**
     * Accepts both symbols ("kg", "L") and enum names ("KG", "l"), case-insensitively.
     */
    @JsonCreator
    public static MeasurementUnit fromValue(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return Arrays.stream(values())
                .filter(u -> u.symbol.equalsIgnoreCase(normalized) || u.name().equalsIgnoreCase(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported measurement unit: " + value
                        + ". Supported units: g, kg, ml, L, pcs"));
    }

    @Override
    public String toString() {
        return symbol;
    }
}

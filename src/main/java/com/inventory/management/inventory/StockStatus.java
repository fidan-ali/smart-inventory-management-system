package com.inventory.management.inventory;

import java.math.BigDecimal;

/**
 * Stock level classification. "Low" means the quantity has reached or fallen below the
 * configured minimum threshold.
 */
public enum StockStatus {
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK;

    public static StockStatus evaluate(BigDecimal quantity, BigDecimal minimumThreshold) {
        if (quantity.signum() <= 0) {
            return OUT_OF_STOCK;
        }
        if (quantity.compareTo(minimumThreshold) <= 0) {
            return LOW_STOCK;
        }
        return IN_STOCK;
    }
}

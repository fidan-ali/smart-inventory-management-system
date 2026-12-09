package com.inventory.management.inventory.event;

import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.inventory.StockStatus;

import java.math.BigDecimal;

/**
 * Published (synchronously, inside the stock-changing transaction) whenever an inventory item
 * moves between {@link StockStatus} states. Listeners that persist data therefore commit or roll
 * back together with the stock change.
 */
public record StockStatusChangedEvent(
        Long businessId,
        Long inventoryId,
        String productName,
        StockStatus previousStatus,
        StockStatus newStatus,
        BigDecimal currentQuantity,
        BigDecimal minimumStockThreshold,
        MeasurementUnit unit) {
}

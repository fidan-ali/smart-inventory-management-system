package com.inventory.management.notification;

import com.inventory.management.inventory.StockStatus;

import java.util.Optional;

/**
 * Decides which notification (if any) a stock status transition produces.
 * <ul>
 *     <li>IN_STOCK to LOW_STOCK: LOW_STOCK</li>
 *     <li>anything to OUT_OF_STOCK: OUT_OF_STOCK</li>
 *     <li>LOW_STOCK/OUT_OF_STOCK to IN_STOCK: STOCK_RESTORED</li>
 *     <li>OUT_OF_STOCK to LOW_STOCK: none, the item was already alerted and is still below threshold</li>
 * </ul>
 * Since transitions are only emitted on state changes, an item that stays low never produces a
 * second LOW_STOCK alert until it has been restored above the threshold first.
 */
public final class StockAlertPolicy {

    private StockAlertPolicy() {
    }

    public static Optional<NotificationType> notificationFor(StockStatus previous, StockStatus current) {
        if (previous == current) {
            return Optional.empty();
        }
        return switch (current) {
            case OUT_OF_STOCK -> Optional.of(NotificationType.OUT_OF_STOCK);
            case LOW_STOCK -> previous == StockStatus.IN_STOCK ? Optional.of(NotificationType.LOW_STOCK)
                    : Optional.empty();
            case IN_STOCK -> Optional.of(NotificationType.STOCK_RESTORED);
        };
    }
}

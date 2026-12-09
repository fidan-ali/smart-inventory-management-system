package com.inventory.management.notification;

import com.inventory.management.common.unit.UnitConverter;
import com.inventory.management.inventory.event.StockStatusChangedEvent;
import org.springframework.stereotype.Component;

/**
 * Builds human-readable notification titles and bodies.
 */
@Component
public class NotificationMessageFactory {

    public String title(NotificationType type) {
        return switch (type) {
            case LOW_STOCK -> "⚠️ LOW STOCK ALERT";
            case OUT_OF_STOCK -> "🚫 OUT OF STOCK ALERT";
            case STOCK_RESTORED -> "✅ STOCK RESTORED";
        };
    }

    public String message(NotificationType type, String businessName, StockStatusChangedEvent event) {
        String remaining = UnitConverter.format(event.currentQuantity()) + " " + event.unit();
        String minimum = UnitConverter.format(event.minimumStockThreshold()) + " " + event.unit();
        String action = switch (type) {
            case LOW_STOCK -> "Please restock this product.";
            case OUT_OF_STOCK -> "This product is out of stock. Recipes using it cannot be sold until it is restocked.";
            case STOCK_RESTORED -> "Stock is back above the minimum threshold.";
        };
        return "Business: " + businessName + "\n"
                + "Product: " + event.productName() + "\n"
                + (type == NotificationType.STOCK_RESTORED ? "Current stock: " : "Remaining stock: ") + remaining + "\n"
                + "Minimum required: " + minimum + "\n"
                + action;
    }
}

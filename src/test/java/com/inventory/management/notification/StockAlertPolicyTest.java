package com.inventory.management.notification;

import com.inventory.management.inventory.StockStatus;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static com.inventory.management.inventory.StockStatus.IN_STOCK;
import static com.inventory.management.inventory.StockStatus.LOW_STOCK;
import static com.inventory.management.inventory.StockStatus.OUT_OF_STOCK;
import static org.assertj.core.api.Assertions.assertThat;

class StockAlertPolicyTest {

    @Test
    void transitionsProduceExpectedNotifications() {
        assertThat(alert(IN_STOCK, LOW_STOCK)).contains(NotificationType.LOW_STOCK);
        assertThat(alert(IN_STOCK, OUT_OF_STOCK)).contains(NotificationType.OUT_OF_STOCK);
        assertThat(alert(LOW_STOCK, OUT_OF_STOCK)).contains(NotificationType.OUT_OF_STOCK);
        assertThat(alert(LOW_STOCK, IN_STOCK)).contains(NotificationType.STOCK_RESTORED);
        assertThat(alert(OUT_OF_STOCK, IN_STOCK)).contains(NotificationType.STOCK_RESTORED);
    }

    @Test
    void noNotificationWithoutTransitionOrWhenAlreadyAlerted() {
        for (StockStatus status : StockStatus.values()) {
            assertThat(alert(status, status)).isEmpty();
        }
        // restocked from out of stock but still below threshold: already alerted, no second LOW_STOCK
        assertThat(alert(OUT_OF_STOCK, LOW_STOCK)).isEmpty();
    }

    @Test
    void statusIsLowWhenQuantityReachesThresholdExactly() {
        var threshold = new java.math.BigDecimal("500");
        assertThat(StockStatus.evaluate(new java.math.BigDecimal("500.0001"), threshold)).isEqualTo(IN_STOCK);
        assertThat(StockStatus.evaluate(new java.math.BigDecimal("500"), threshold)).isEqualTo(LOW_STOCK);
        assertThat(StockStatus.evaluate(new java.math.BigDecimal("0.0001"), threshold)).isEqualTo(LOW_STOCK);
        assertThat(StockStatus.evaluate(java.math.BigDecimal.ZERO, threshold)).isEqualTo(OUT_OF_STOCK);
    }

    private Optional<NotificationType> alert(StockStatus from, StockStatus to) {
        return StockAlertPolicy.notificationFor(from, to);
    }
}

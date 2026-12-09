package com.inventory.management.common.exception;

import com.inventory.management.common.unit.MeasurementUnit;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

/**
 * Raised when a stock deduction would drive inventory below zero. Carries every shortage
 * so that clients can show the full picture in a single round trip.
 */
@Getter
public class InsufficientStockException extends ApiException {

    private final transient List<Shortage> shortages;

    public InsufficientStockException(List<Shortage> shortages) {
        super(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "Insufficient stock for " + shortages.size() + " item(s)");
        this.shortages = List.copyOf(shortages);
    }

    public record Shortage(Long inventoryId, String productName, BigDecimal required, BigDecimal available,
                           MeasurementUnit unit) {
    }
}

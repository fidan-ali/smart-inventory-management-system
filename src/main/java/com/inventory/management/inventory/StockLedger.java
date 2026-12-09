package com.inventory.management.inventory;

import com.inventory.management.common.exception.BadRequestException;
import com.inventory.management.common.exception.InsufficientStockException;
import com.inventory.management.inventory.event.StockStatusChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * The single place where inventory quantities change. Callers must hold a pessimistic lock on the
 * inventory row (see {@link InventoryLocker}) and run inside a transaction.
 */
@Component
public class StockLedger {

    private final StockMovementRepository movementRepository;
    private final ApplicationEventPublisher eventPublisher;

    public StockLedger(StockMovementRepository movementRepository, ApplicationEventPublisher eventPublisher) {
        this.movementRepository = movementRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Applies a signed quantity change (already expressed in the inventory's unit), records the
     * movement and re-evaluates the alert state.
     *
     * @throws InsufficientStockException if the change would make stock negative
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement apply(Inventory inventory, BigDecimal delta, MovementType type, Long referenceId,
                               Long userId, String note) {
        if (delta.signum() == 0) {
            throw new BadRequestException("Stock change must not be zero");
        }
        BigDecimal previous = inventory.getCurrentQuantity();
        BigDecimal next = previous.add(delta);
        if (next.signum() < 0) {
            throw new InsufficientStockException(List.of(new InsufficientStockException.Shortage(
                    inventory.getId(), inventory.getProduct().getName(), delta.negate(), previous, inventory.getUnit())));
        }
        inventory.setCurrentQuantity(next);
        StockMovement movement = movementRepository.save(
                new StockMovement(inventory, type, delta, previous, next, referenceId, note, userId));
        reevaluateAlertState(inventory);
        return movement;
    }

    /**
     * Publishes a {@link StockStatusChangedEvent} if the stock status differs from the last
     * alerted state. Because the caller holds the row lock, concurrent transactions observe
     * transitions one at a time, which rules out duplicate alerts.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reevaluateAlertState(Inventory inventory) {
        StockStatus previous = inventory.getAlertState();
        StockStatus current = inventory.currentStatus();
        if (previous == current) {
            return;
        }
        inventory.setAlertState(current);
        eventPublisher.publishEvent(new StockStatusChangedEvent(inventory.getBusinessId(), inventory.getId(),
                inventory.getProduct().getName(), previous, current, inventory.getCurrentQuantity(),
                inventory.getMinimumStockThreshold(), inventory.getUnit()));
    }
}

package com.inventory.management.inventory;

import com.inventory.management.inventory.dto.InventoryResponse;
import com.inventory.management.inventory.dto.StockMovementResponse;
import org.springframework.stereotype.Component;

@Component
public class InventoryMapper {

    public InventoryResponse toResponse(Inventory inventory) {
        return new InventoryResponse(inventory.getId(), inventory.getProduct().getId(), inventory.getProduct().getName(),
                inventory.getProduct().getCategory(), inventory.getCurrentQuantity(),
                inventory.getMinimumStockThreshold(), inventory.getUnit(), inventory.currentStatus(),
                inventory.getCreatedAt(), inventory.getUpdatedAt());
    }

    public StockMovementResponse toResponse(StockMovement movement) {
        Inventory inventory = movement.getInventory();
        return new StockMovementResponse(movement.getId(), inventory.getId(), inventory.getProduct().getName(),
                movement.getMovementType(), movement.getQuantity(), movement.getPreviousQuantity(),
                movement.getNewQuantity(), inventory.getUnit(), movement.getReferenceId(), movement.getNote(),
                movement.isSample(), movement.getCreatedBy(), movement.getCreatedAt());
    }
}

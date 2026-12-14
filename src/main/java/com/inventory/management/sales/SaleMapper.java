package com.inventory.management.sales;

import com.inventory.management.inventory.StockMovement;
import com.inventory.management.sales.dto.IngredientDeductionResponse;
import com.inventory.management.sales.dto.SaleItemResponse;
import com.inventory.management.sales.dto.SaleResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SaleMapper {

    public SaleResponse toResponse(Sale sale, List<StockMovement> movements) {
        return new SaleResponse(sale.getId(), sale.getSoldBy(), sale.getTotalAmount(), sale.getNote(),
                sale.isSample(), sale.getCreatedAt(), sale.getItems().stream().map(this::toResponse).toList(),
                movements == null ? null : movements.stream().map(this::toDeduction).toList());
    }

    private SaleItemResponse toResponse(SaleItem item) {
        return new SaleItemResponse(item.getId(), item.getRecipe().getId(), item.getRecipeName(), item.getQuantity(),
                item.getUnitPrice(), item.getLineTotal());
    }

    private IngredientDeductionResponse toDeduction(StockMovement movement) {
        return new IngredientDeductionResponse(movement.getInventory().getId(),
                movement.getInventory().getProduct().getName(), movement.getQuantity().negate(),
                movement.getNewQuantity(), movement.getInventory().getUnit());
    }
}

package com.inventory.management.recipe;

import com.inventory.management.common.unit.UnitConverter;
import com.inventory.management.inventory.Inventory;
import com.inventory.management.recipe.dto.RecipeIngredientResponse;
import com.inventory.management.recipe.dto.RecipeResponse;
import org.springframework.stereotype.Component;

@Component
public class RecipeMapper {

    public RecipeResponse toResponse(Recipe recipe) {
        return new RecipeResponse(recipe.getId(), recipe.getName(), recipe.getDescription(), recipe.getSellingPrice(),
                recipe.isActive(), recipe.getItems().stream().map(this::toResponse).toList(), recipe.getCreatedAt(),
                recipe.getUpdatedAt());
    }

    public RecipeIngredientResponse toResponse(RecipeItem item) {
        Inventory inventory = item.getInventory();
        return new RecipeIngredientResponse(item.getId(), inventory.getId(), inventory.getProduct().getName(),
                item.getQuantity(), item.getUnit(),
                UnitConverter.convert(item.getQuantity(), item.getUnit(), inventory.getUnit()), inventory.getUnit());
    }
}

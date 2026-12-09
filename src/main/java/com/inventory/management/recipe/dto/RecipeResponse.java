package com.inventory.management.recipe.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record RecipeResponse(
        Long id,
        String name,
        String description,
        BigDecimal sellingPrice,
        boolean active,
        List<RecipeIngredientResponse> ingredients,
        Instant createdAt,
        Instant updatedAt) {
}

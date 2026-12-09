package com.inventory.management.recipe.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateRecipeRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @DecimalMin("0") @Digits(integer = 17, fraction = 2) BigDecimal sellingPrice,
        @Size(max = 50) List<@Valid RecipeIngredientRequest> ingredients) {
}

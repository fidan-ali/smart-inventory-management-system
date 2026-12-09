package com.inventory.management.sales.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SaleLineRequest(@NotNull Long recipeId, @NotNull @Min(1) @Max(1000) Integer quantity) {
}

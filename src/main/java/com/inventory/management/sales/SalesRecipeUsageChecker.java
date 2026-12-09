package com.inventory.management.sales;

import com.inventory.management.recipe.RecipeUsageChecker;
import org.springframework.stereotype.Component;

@Component
class SalesRecipeUsageChecker implements RecipeUsageChecker {

    private final SaleItemRepository saleItemRepository;

    SalesRecipeUsageChecker(SaleItemRepository saleItemRepository) {
        this.saleItemRepository = saleItemRepository;
    }

    @Override
    public boolean isUsedInSales(Long recipeId) {
        return saleItemRepository.existsByRecipeId(recipeId);
    }
}

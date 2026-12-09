package com.inventory.management.recipe;

/**
 * Tells whether a recipe is referenced by historical data. Implemented by the sales module so
 * that the recipe module does not depend on it.
 */
public interface RecipeUsageChecker {

    boolean isUsedInSales(Long recipeId);
}

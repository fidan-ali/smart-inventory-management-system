package com.inventory.management.recipe;

import com.inventory.management.common.unit.UnitConverter;

import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;

/**
 * Computes the total quantity of every inventory ingredient needed for a set of recipe portions,
 * expressed in each inventory item's own unit. Ingredients shared between recipes are summed.
 */
public final class RecipeRequirementCalculator {

    private RecipeRequirementCalculator() {
    }

    /**
     * @param portions recipe to number of portions sold
     * @return inventory id to required quantity (in the inventory's unit), ordered by inventory id
     */
    public static Map<Long, BigDecimal> requiredQuantities(Map<Recipe, Integer> portions) {
        Map<Long, BigDecimal> required = new TreeMap<>();
        portions.forEach((recipe, count) -> {
            if (count == null || count <= 0) {
                throw new IllegalArgumentException("Portion count must be positive");
            }
            for (RecipeItem item : recipe.getItems()) {
                BigDecimal perPortion = UnitConverter.convert(item.getQuantity(), item.getUnit(),
                        item.getInventory().getUnit());
                required.merge(item.getInventory().getId(), perPortion.multiply(BigDecimal.valueOf(count)),
                        BigDecimal::add);
            }
        });
        return required;
    }
}

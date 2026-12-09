package com.inventory.management.recipe;

import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.inventory.Inventory;
import com.inventory.management.product.Product;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecipeRequirementCalculatorTest {

    private final Inventory beans = inventory(1L, "Coffee Beans", MeasurementUnit.KG);
    private final Inventory milk = inventory(2L, "Milk", MeasurementUnit.L);
    private final Inventory sugar = inventory(3L, "Sugar", MeasurementUnit.G);

    @Test
    void latteRequirementsAreConvertedToEachStockUnit() {
        Recipe latte = recipe("Latte", item(beans, "18", MeasurementUnit.G), item(milk, "200", MeasurementUnit.ML),
                item(sugar, "5", MeasurementUnit.G));

        Map<Long, BigDecimal> required = RecipeRequirementCalculator.requiredQuantities(Map.of(latte, 1));

        assertThat(required.get(1L)).isEqualByComparingTo("0.018"); // kg
        assertThat(required.get(2L)).isEqualByComparingTo("0.2");   // L
        assertThat(required.get(3L)).isEqualByComparingTo("5");     // g
    }

    @Test
    void quantitiesScaleWithPortionsAndSumAcrossRecipes() {
        Recipe latte = recipe("Latte", item(beans, "18", MeasurementUnit.G), item(milk, "200", MeasurementUnit.ML));
        Recipe espresso = recipe("Espresso", item(beans, "9", MeasurementUnit.G));
        Map<Recipe, Integer> portions = new LinkedHashMap<>();
        portions.put(latte, 3);
        portions.put(espresso, 2);

        Map<Long, BigDecimal> required = RecipeRequirementCalculator.requiredQuantities(portions);

        assertThat(required).hasSize(2);
        assertThat(required.get(1L)).isEqualByComparingTo("0.072"); // 3*18 + 2*9 = 72 g
        assertThat(required.get(2L)).isEqualByComparingTo("0.6");
    }

    @Test
    void rejectsNonPositivePortions() {
        Recipe latte = recipe("Latte", item(beans, "18", MeasurementUnit.G));
        assertThatThrownBy(() -> RecipeRequirementCalculator.requiredQuantities(Map.of(latte, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Inventory inventory(Long id, String name, MeasurementUnit unit) {
        Product product = new Product(1L, name, null, null, unit);
        Inventory inventory = new Inventory(1L, product, BigDecimal.ZERO);
        ReflectionTestUtils.setField(inventory, "id", id);
        return inventory;
    }

    private static RecipeItem item(Inventory inventory, String quantity, MeasurementUnit unit) {
        return new RecipeItem(inventory, new BigDecimal(quantity), unit);
    }

    private static Recipe recipe(String name, RecipeItem... items) {
        Recipe recipe = new Recipe(1L, name, null, null);
        ReflectionTestUtils.setField(recipe, "id", (long) name.hashCode());
        for (RecipeItem item : items) {
            recipe.addItem(item);
        }
        return recipe;
    }
}

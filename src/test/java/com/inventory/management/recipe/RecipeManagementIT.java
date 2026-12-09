package com.inventory.management.recipe;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RecipeManagementIT extends InventoryFixtures {

    private TestUser manager;
    private Long businessId;
    private Long beans;
    private Long milk;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("recipe-manager");
        businessId = createBusiness(manager, "Recipe Cafe");
        beans = stockedItem(manager, businessId, "Coffee Beans", "kg", "1", "0.5");
        milk = stockedItem(manager, businessId, "Milk", "L", "20", "5");
    }

    @Test
    void createsRecipeWithIngredientsShownInRecipeAndStockUnits() throws Exception {
        JsonNode latte = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of(
                "name", "Latte", "sellingPrice", "4.50",
                "ingredients", List.of(
                        Map.of("inventoryId", beans, "quantity", "18", "unit", "g"),
                        Map.of("inventoryId", milk, "quantity", "200", "unit", "ml"))), 201, businessId);

        assertThat(latte.get("ingredients")).hasSize(2);
        JsonNode beansLine = latte.get("ingredients").get(0);
        assertThat(beansLine.get("productName").asText()).isEqualTo("Coffee Beans");
        assertThat(beansLine.get("quantityInStockUnit").decimalValue()).isEqualByComparingTo("0.018");
        assertThat(beansLine.get("stockUnit").asText()).isEqualTo("kg");
    }

    @Test
    void ingredientManagementValidatesUnitsAndDuplicates() throws Exception {
        Long recipeId = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Espresso"), 201,
                businessId).get("id").asLong();

        postJson("/api/v1/businesses/{b}/recipes/{r}/ingredients", manager,
                Map.of("inventoryId", beans, "quantity", "200", "unit", "ml"), 422, businessId, recipeId);
        JsonNode withBeans = postJson("/api/v1/businesses/{b}/recipes/{r}/ingredients", manager,
                Map.of("inventoryId", beans, "quantity", "9", "unit", "g"), 201, businessId, recipeId);
        postJson("/api/v1/businesses/{b}/recipes/{r}/ingredients", manager,
                Map.of("inventoryId", beans, "quantity", "9", "unit", "g"), 409, businessId, recipeId);

        Long itemId = withBeans.at("/ingredients/0/id").asLong();
        JsonNode updated = putJson("/api/v1/businesses/{b}/recipes/{r}/ingredients/{i}", manager,
                Map.of("quantity", "18", "unit", "g"), 200, businessId, recipeId, itemId);
        assertThat(updated.at("/ingredients/0/quantity").decimalValue()).isEqualByComparingTo("18");

        JsonNode removed = deleteJson("/api/v1/businesses/{b}/recipes/{r}/ingredients/{i}", manager, 200,
                businessId, recipeId, itemId);
        assertThat(removed.get("ingredients")).isEmpty();
    }

    @Test
    void ingredientsFromAnotherBusinessAreRejected() throws Exception {
        TestUser otherManager = registerUser("other-manager");
        Long otherBusiness = createBusiness(otherManager, "Competitor");
        Long foreignInventory = stockedItem(otherManager, otherBusiness, "Their Beans", "g", "1000", "100");

        postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Stolen Latte",
                "ingredients", List.of(Map.of("inventoryId", foreignInventory, "quantity", "18", "unit", "g"))),
                404, businessId);
    }

    @Test
    void unusedRecipeIsDeletedAndNamesAreUniquePerBusiness() throws Exception {
        Long recipeId = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Mocha"), 201,
                businessId).get("id").asLong();
        postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "mocha"), 409, businessId);

        deleteJson("/api/v1/businesses/{b}/recipes/{r}", manager, 204, businessId, recipeId);
        getJson("/api/v1/businesses/{b}/recipes/{r}", manager, 404, businessId, recipeId);
    }
}

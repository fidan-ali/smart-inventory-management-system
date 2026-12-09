package com.inventory.management.sales;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SaleTransactionIT extends InventoryFixtures {

    @Autowired
    private JdbcTemplate jdbc;

    private TestUser manager;
    private TestUser employee;
    private Long businessId;
    private Long beans;
    private Long milk;
    private Long sugar;
    private Long latte;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("sales-manager");
        employee = registerUser("barista");
        businessId = createBusiness(manager, "Coffee Shop");
        addMember(manager, businessId, employee, "EMPLOYEE");
        beans = stockedItem(manager, businessId, "Coffee Beans", "g", "1000", "500");
        milk = stockedItem(manager, businessId, "Milk", "L", "20", "2");
        sugar = stockedItem(manager, businessId, "Sugar", "kg", "10", "1");
        latte = createRecipe("Latte", "4.50", List.of(
                ingredient(beans, "18", "g"), ingredient(milk, "200", "ml"), ingredient(sugar, "5", "g")));
    }

    @Test
    void sellingOneLatteDeductsEveryIngredientInItsStockUnit() throws Exception {
        JsonNode sale = sell(employee, Map.of(latte, 1), 201);

        assertThat(sale.get("totalAmount").decimalValue()).isEqualByComparingTo("4.50");
        assertThat(sale.get("deductions")).hasSize(3);
        assertThat(quantity(beans)).isEqualByComparingTo("982");
        assertThat(quantity(milk)).isEqualByComparingTo("19.8");
        assertThat(quantity(sugar)).isEqualByComparingTo("9.995");

        JsonNode details = getJson("/api/v1/businesses/{b}/sales/{s}", manager, 200, businessId,
                sale.get("id").asLong());
        assertThat(details.get("deductions")).hasSize(3);
        Integer saleMovements = jdbc.queryForObject(
                "select count(*) from stock_movement where reference_id = ? and movement_type = 'SALE'",
                Integer.class, sale.get("id").asLong());
        assertThat(saleMovements).isEqualTo(3);
    }

    @Test
    void multiRecipeSaleAggregatesSharedIngredients() throws Exception {
        Long espresso = createRecipe("Espresso", "2.00", List.of(ingredient(beans, "9", "g")));

        JsonNode sale = sell(employee, Map.of(latte, 2, espresso, 3), 201);

        assertThat(sale.get("items")).hasSize(2);
        assertThat(sale.get("totalAmount").decimalValue()).isEqualByComparingTo("15.00");
        // 2 x 18 g + 3 x 9 g = 63 g, recorded as a single movement for the shared ingredient
        assertThat(quantity(beans)).isEqualByComparingTo("937");
        assertThat(sale.get("deductions")).hasSize(3);
    }

    @Test
    void saleFailsAtomicallyWhenAnyIngredientIsInsufficient() throws Exception {
        stockOut(manager, businessId, sugar, "9.99", "kg", "WASTE", 201); // 10 g of sugar left
        long movementsBefore = movementCount();

        JsonNode error = sell(employee, Map.of(latte, 3), 409); // needs 15 g sugar

        assertThat(error.get("code").asText()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(error.get("details")).hasSize(1);
        assertThat(error.at("/details/0/productName").asText()).isEqualTo("Sugar");
        // nothing was deducted, no sale and no movement persisted
        assertThat(quantity(beans)).isEqualByComparingTo("1000");
        assertThat(quantity(milk)).isEqualByComparingTo("20");
        assertThat(quantity(sugar)).isEqualByComparingTo("0.01");
        assertThat(movementCount()).isEqualTo(movementsBefore);
        assertThat(jdbc.queryForObject("select count(*) from sale where business_id = ?", Integer.class, businessId))
                .isZero();
    }

    @Test
    void invalidSalesAreRejected() throws Exception {
        Long empty = createRecipe("Empty", null, List.of());
        sell(employee, Map.of(empty, 1), 422);
        sell(employee, Map.of(latte, 0), 400);
        sell(employee, Map.of(999_999L, 1), 404);
        postJson("/api/v1/businesses/{b}/sales", employee, Map.of("items", List.of()), 400, businessId);

        putJson("/api/v1/businesses/{b}/recipes/{r}", manager, Map.of("name", "Latte", "active", false), 200,
                businessId, latte);
        sell(employee, Map.of(latte, 1), 422);
    }

    @Test
    void recipeWithSalesHistoryIsArchivedInsteadOfDeleted() throws Exception {
        sell(employee, Map.of(latte, 1), 201);

        JsonNode result = deleteJson("/api/v1/businesses/{b}/recipes/{r}", manager, 200, businessId, latte);

        assertThat(result.get("archived").asBoolean()).isTrue();
        assertThat(getJson("/api/v1/businesses/{b}/recipes/{r}", manager, 200, businessId, latte)
                .get("active").asBoolean()).isFalse();
    }

    @Test
    void salesHistoryIsListed() throws Exception {
        sell(employee, Map.of(latte, 1), 201);
        sell(employee, Map.of(latte, 2), 201);

        JsonNode page = getJson("/api/v1/businesses/{b}/sales", manager, 200, businessId);

        assertThat(page.get("totalElements").asInt()).isEqualTo(2);
        assertThat(page.at("/content/0/items/0/quantity").asInt()).isEqualTo(2);
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> ingredient(Long inventoryId, String quantity, String unit) {
        return Map.of("inventoryId", inventoryId, "quantity", quantity, "unit", unit);
    }

    private Long createRecipe(String name, String price, List<Map<String, Object>> ingredients) throws Exception {
        var body = new java.util.HashMap<String, Object>(Map.of("name", name, "ingredients", ingredients));
        if (price != null) {
            body.put("sellingPrice", price);
        }
        return postJson("/api/v1/businesses/{b}/recipes", manager, body, 201, businessId).get("id").asLong();
    }

    private JsonNode sell(TestUser user, Map<Long, Integer> lines, int expectedStatus) throws Exception {
        List<Map<String, Object>> items = lines.entrySet().stream()
                .map(e -> Map.<String, Object>of("recipeId", e.getKey(), "quantity", e.getValue()))
                .toList();
        return postJson("/api/v1/businesses/{b}/sales", user, Map.of("items", items), expectedStatus, businessId);
    }

    private java.math.BigDecimal quantity(Long inventoryId) throws Exception {
        return inventory(manager, businessId, inventoryId).get("currentQuantity").decimalValue();
    }

    private long movementCount() {
        return jdbc.queryForObject("select count(*) from stock_movement where business_id = ?", Long.class, businessId);
    }
}

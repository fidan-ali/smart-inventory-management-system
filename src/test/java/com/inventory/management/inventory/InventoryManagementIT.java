package com.inventory.management.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryManagementIT extends InventoryFixtures {

    private TestUser manager;
    private TestUser employee;
    private Long businessId;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("inv-manager");
        employee = registerUser("inv-employee");
        businessId = createBusiness(manager, "Coffee Shop");
        addMember(manager, businessId, employee, "EMPLOYEE");
    }

    @Test
    void createsInventoryInBaseUnitConvertingFromRequestUnit() throws Exception {
        Long productId = createProduct(manager, businessId, "Coffee Beans", "g");

        JsonNode created = createInventory(manager, businessId, productId, "1.5", "0.5", "kg");

        assertThat(created.get("unit").asText()).isEqualTo("g");
        assertThat(created.get("currentQuantity").decimalValue()).isEqualByComparingTo("1500");
        assertThat(created.get("minimumStockThreshold").decimalValue()).isEqualByComparingTo("500");
        assertThat(created.get("status").asText()).isEqualTo("IN_STOCK");

        JsonNode history = getJson("/api/v1/businesses/{b}/inventory/{i}/movements", manager, 200, businessId,
                created.get("id").asLong());
        assertThat(history.get("content")).hasSize(1);
        assertThat(history.at("/content/0/movementType").asText()).isEqualTo("INITIAL_STOCK");
    }

    @Test
    void stockInAndOutAreRecordedAsMovementsWithBalances() throws Exception {
        Long milk = stockedItem(manager, businessId, "Milk", "ml", "20000", "5000");

        stockIn(employee, businessId, milk, "2", "L", "PURCHASE", 201);
        JsonNode waste = stockOut(employee, businessId, milk, "500", null, "WASTE", 201);

        assertThat(waste.get("quantity").decimalValue()).isEqualByComparingTo("-500");
        assertThat(waste.get("previousQuantity").decimalValue()).isEqualByComparingTo("22000");
        assertThat(waste.get("newQuantity").decimalValue()).isEqualByComparingTo("21500");
        assertThat(inventory(manager, businessId, milk).get("currentQuantity").decimalValue())
                .isEqualByComparingTo("21500");

        JsonNode history = getJson("/api/v1/businesses/{b}/inventory/{i}/movements", manager, 200, businessId, milk);
        assertThat(history.get("totalElements").asInt()).isEqualTo(3);
    }

    @Test
    void deductionBeyondAvailableStockIsRejectedWithoutSideEffects() throws Exception {
        Long sugar = stockedItem(manager, businessId, "Sugar", "kg", "1", "0.2");

        JsonNode error = stockOut(manager, businessId, sugar, "1001", "g", "WASTE", 409);

        assertThat(error.get("code").asText()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(error.at("/details/0/available").decimalValue()).isEqualByComparingTo("1");
        assertThat(inventory(manager, businessId, sugar).get("currentQuantity").decimalValue())
                .isEqualByComparingTo("1");
        assertThat(getJson("/api/v1/businesses/{b}/inventory/{i}/movements", manager, 200, businessId, sugar)
                .get("totalElements").asInt()).isEqualTo(1);
    }

    @Test
    void incompatibleUnitsAreRejected() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "1000", "100");

        JsonNode error = stockIn(manager, businessId, beans, "1", "L", "PURCHASE", 422);

        assertThat(error.get("message").asText()).contains("Incompatible units");
    }

    @Test
    void movementTypeMustMatchDirectionAndManualAdjustmentNeedsManager() throws Exception {
        Long cups = stockedItem(manager, businessId, "Paper Cups", "pcs", "100", "20");

        stockIn(manager, businessId, cups, "5", null, "WASTE", 400);
        stockIn(manager, businessId, cups, "5", null, "SALE", 400);
        stockOut(employee, businessId, cups, "5", null, "MANUAL_ADJUSTMENT", 403);
        stockOut(manager, businessId, cups, "5", null, "MANUAL_ADJUSTMENT", 201);
    }

    @Test
    void lowStockListReflectsThresholdChanges() throws Exception {
        Long butter = stockedItem(manager, businessId, "Butter", "g", "800", "500");
        assertThat(getJson("/api/v1/businesses/{b}/inventory/low-stock", manager, 200, businessId)).isEmpty();

        JsonNode updated = putJson("/api/v1/businesses/{b}/inventory/{i}/threshold", manager,
                Map.of("minimumStockThreshold", "1", "unit", "kg"), 200, businessId, butter);
        assertThat(updated.get("status").asText()).isEqualTo("LOW_STOCK");

        JsonNode low = getJson("/api/v1/businesses/{b}/inventory/low-stock", employee, 200, businessId);
        assertThat(low).hasSize(1);
        assertThat(low.get(0).get("minimumStockThreshold").decimalValue()).isEqualByComparingTo(new BigDecimal("1000"));
        putJson("/api/v1/businesses/{b}/inventory/{i}/threshold", employee,
                Map.of("minimumStockThreshold", "1"), 403, businessId, butter);
    }

    @Test
    void productManagementRulesAreEnforced() throws Exception {
        Long productId = createProduct(manager, businessId, "Vanilla Syrup", "ml");
        postJson("/api/v1/businesses/{b}/products", manager,
                Map.of("name", "vanilla syrup", "baseUnit", "ml"), 409, businessId);
        postJson("/api/v1/businesses/{b}/products", employee,
                Map.of("name", "Caramel", "baseUnit", "ml"), 403, businessId);

        createInventory(manager, businessId, productId, "1000", "100", null);

        putJson("/api/v1/businesses/{b}/products/{p}", manager,
                Map.of("name", "Vanilla Syrup", "baseUnit", "g"), 409, businessId, productId);
        deleteJson("/api/v1/businesses/{b}/products/{p}", manager, 409, businessId, productId);

        Long unused = createProduct(manager, businessId, "Unused", "pcs");
        deleteJson("/api/v1/businesses/{b}/products/{p}", manager, 204, businessId, unused);
        getJson("/api/v1/businesses/{b}/products/{p}", manager, 404, businessId, unused);
    }
}

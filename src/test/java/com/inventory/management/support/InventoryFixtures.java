package com.inventory.management.support;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

/**
 * Convenience API for building inventory data through the public REST endpoints.
 */
public abstract class InventoryFixtures extends AbstractIntegrationTest {

    protected Long createProduct(TestUser manager, Long businessId, String name, String baseUnit) throws Exception {
        return postJson("/api/v1/businesses/{b}/products", manager,
                Map.of("name", name, "category", "Ingredients", "baseUnit", baseUnit), 201, businessId)
                .get("id").asLong();
    }

    protected JsonNode createInventory(TestUser manager, Long businessId, Long productId, String initialQuantity,
                                       String threshold, String unit) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("productId", productId);
        body.put("initialQuantity", initialQuantity);
        body.put("minimumStockThreshold", threshold);
        if (unit != null) {
            body.put("unit", unit);
        }
        return postJson("/api/v1/businesses/{b}/inventory", manager, body, 201, businessId);
    }

    protected Long stockedItem(TestUser manager, Long businessId, String name, String baseUnit, String quantity,
                               String threshold) throws Exception {
        Long productId = createProduct(manager, businessId, name, baseUnit);
        return createInventory(manager, businessId, productId, quantity, threshold, null).get("id").asLong();
    }

    protected JsonNode inventory(TestUser user, Long businessId, Long inventoryId) throws Exception {
        return getJson("/api/v1/businesses/{b}/inventory/{i}", user, 200, businessId, inventoryId);
    }

    protected JsonNode stockIn(TestUser user, Long businessId, Long inventoryId, String quantity, String unit,
                               String type, int expectedStatus) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("quantity", quantity, "movementType", type));
        if (unit != null) {
            body.put("unit", unit);
        }
        return postJson("/api/v1/businesses/{b}/inventory/{i}/stock-in", user, body, expectedStatus, businessId,
                inventoryId);
    }

    protected JsonNode stockOut(TestUser user, Long businessId, Long inventoryId, String quantity, String unit,
                                String type, int expectedStatus) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("quantity", quantity, "movementType", type));
        if (unit != null) {
            body.put("unit", unit);
        }
        return postJson("/api/v1/businesses/{b}/inventory/{i}/stock-out", user, body, expectedStatus, businessId,
                inventoryId);
    }
}

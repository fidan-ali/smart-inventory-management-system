package com.inventory.management.reporting;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data needed by the demand-forecasting service: tracking start date, out-of-stock days and a well-defined day
 * boundary (the business's time zone).
 */
class AiInsightsSupportIT extends InventoryFixtures {

    @Autowired
    private JdbcTemplate jdbc;

    private TestUser manager;
    private Long businessId;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("ai-manager");
        businessId = createBusiness(manager, "AI Cafe " + System.nanoTime());
    }

    private void setTimeZone(String zone) throws Exception {
        putJson("/api/v1/businesses/{b}", manager, Map.of("name", "AI Cafe", "timeZone", zone), 200, businessId);
    }

    private void backdateMovement(Long movementId, String instant) {
        jdbc.update("update stock_movement set created_at = ? where id = ?", OffsetDateTime.parse(instant), movementId);
    }

    private List<String> texts(JsonNode array) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.asText()));
        return out;
    }

    @Test
    void inventoryResponseHasTheDateTrackingStarted() throws Exception {
        Long productId = createProduct(manager, businessId, "Beans", "g");

        JsonNode created = createInventory(manager, businessId, productId, "100", "10", null);

        assertThat(created.get("trackedSince").asText()).isNotBlank();
        JsonNode fetched = inventory(manager, businessId, created.get("id").asLong());
        assertThat(fetched.get("trackedSince").asText()).isEqualTo(created.get("trackedSince").asText());
        JsonNode overview = getJson("/api/v1/businesses/{b}/reports/inventory-overview", manager, 200, businessId);
        assertThat(overview.at("/items/0/trackedSince").asText()).isEqualTo(created.get("trackedSince").asText());
    }

    @Test
    void businessTimeZoneDefaultsToBakuCanBeSetAndIsValidated() throws Exception {
        assertThat(getJson("/api/v1/businesses/{b}", manager, 200, businessId).get("timeZone").asText())
                .isEqualTo("Asia/Baku");

        JsonNode utc = postJson("/api/v1/businesses", manager, Map.of("name", "UTC Cafe", "timeZone", "UTC"), 201);
        assertThat(utc.get("timeZone").asText()).isEqualTo("UTC");

        postJson("/api/v1/businesses", manager, Map.of("name", "Bad Zone", "timeZone", "Mars/Olympus"), 400);
        putJson("/api/v1/businesses/{b}", manager, Map.of("name", "AI Cafe", "timeZone", "Nowhere/City"), 400, businessId);
        setTimeZone("Europe/London");
        assertThat(getJson("/api/v1/businesses/{b}", manager, 200, businessId).get("timeZone").asText())
                .isEqualTo("Europe/London");
    }

    @Test
    void dailyReportsGroupByTheBusinessDayNotByUtcDay() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "1000", "100");
        Long recipe = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Espresso", "sellingPrice", "2.00",
                "ingredients", List.of(Map.of("inventoryId", beans, "quantity", "9", "unit", "g"))), 201, businessId)
                .get("id").asLong();
        JsonNode sale = postJson("/api/v1/businesses/{b}/sales", manager,
                Map.of("items", List.of(Map.of("recipeId", recipe, "quantity", 2))), 201, businessId);
        // 21:30 UTC on 10 March is 01:30 on 11 March in Baku (UTC+4)
        long saleId = sale.get("id").asLong();
        jdbc.update("update sale set created_at = ? where id = ?", OffsetDateTime.parse("2026-03-10T21:30:00Z"), saleId);
        jdbc.update("update stock_movement set created_at = ? where reference_id = ? and movement_type = 'SALE'",
                OffsetDateTime.parse("2026-03-10T21:30:00Z"), saleId);
        String query = "?from=2026-03-01&to=2026-03-31";

        JsonNode baku = getJson("/api/v1/businesses/{b}/reports/consumption/{i}" + query, manager, 200, businessId, beans);
        assertThat(baku.get("timeZone").asText()).isEqualTo("Asia/Baku");
        assertThat(baku.at("/daily/0/date").asText()).isEqualTo("2026-03-11");
        assertThat(baku.at("/daily/0/consumed").decimalValue()).isEqualByComparingTo("18");
        JsonNode bakuSales = getJson("/api/v1/businesses/{b}/reports/sales-summary" + query, manager, 200, businessId);
        assertThat(bakuSales.at("/daily/0/date").asText()).isEqualTo("2026-03-11");

        setTimeZone("UTC");
        JsonNode utc = getJson("/api/v1/businesses/{b}/reports/consumption/{i}" + query, manager, 200, businessId, beans);
        assertThat(utc.at("/daily/0/date").asText()).isEqualTo("2026-03-10");
        assertThat(utc.get("timeZone").asText()).isEqualTo("UTC");
        JsonNode utcSales = getJson("/api/v1/businesses/{b}/reports/sales-summary" + query, manager, 200, businessId);
        assertThat(utcSales.at("/daily/0/date").asText()).isEqualTo("2026-03-10");
    }

    @Test
    void consumptionReportListsTheDaysTheItemWasOutOfStock() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "100", "10");
        Long initialId = jdbc.queryForObject(
                "select id from stock_movement where inventory_id = ? and movement_type = 'INITIAL_STOCK'", Long.class, beans);
        Long wasteId = stockOut(manager, businessId, beans, "100", null, "WASTE", 201).get("id").asLong();
        Long purchaseId = stockIn(manager, businessId, beans, "50", null, "PURCHASE", 201).get("id").asLong();
        // empty from 00:30 on 6 March (Baku) until 09:00 on 7 March (Baku)
        backdateMovement(initialId, "2026-03-01T10:00:00Z");
        backdateMovement(wasteId, "2026-03-05T20:30:00Z");
        backdateMovement(purchaseId, "2026-03-07T05:00:00Z");
        String query = "?from=2026-03-01&to=2026-03-31";

        JsonNode baku = getJson("/api/v1/businesses/{b}/reports/consumption/{i}" + query, manager, 200, businessId, beans);
        assertThat(texts(baku.get("outOfStockDays"))).containsExactly("2026-03-06", "2026-03-07");

        setTimeZone("UTC");
        JsonNode utc = getJson("/api/v1/businesses/{b}/reports/consumption/{i}" + query, manager, 200, businessId, beans);
        assertThat(texts(utc.get("outOfStockDays"))).containsExactly("2026-03-05", "2026-03-06", "2026-03-07");

        JsonNode otherRange = getJson("/api/v1/businesses/{b}/reports/consumption/{i}?from=2026-03-08&to=2026-03-31",
                manager, 200, businessId, beans);
        assertThat(otherRange.get("outOfStockDays")).isEmpty();
    }

    @Test
    void anItemWithNoStockSinceItWasCreatedIsOutOfStockOnEveryDaySince() throws Exception {
        Long productId = createProduct(manager, businessId, "Empty Item", "g");
        Long inventoryId = createInventory(manager, businessId, productId, "0", "10", null).get("id").asLong();
        jdbc.update("update inventory set created_at = now() - interval '3 days' where id = ?", inventoryId);

        JsonNode report = getJson("/api/v1/businesses/{b}/reports/consumption/{i}", manager, 200, businessId, inventoryId);

        assertThat(report.get("outOfStockDays").size()).isBetween(3, 5);
        assertThat(report.get("daily")).isEmpty();
    }

    @Test
    void movementAndSalesListsHonourTheBusinessDayBoundary() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "100", "10");
        Long wasteId = stockOut(manager, businessId, beans, "10", null, "WASTE", 201).get("id").asLong();
        backdateMovement(wasteId, "2026-03-10T21:30:00Z"); // 11 March, 01:30 in Baku

        JsonNode onEleventh = getJson("/api/v1/businesses/{b}/reports/stock-movements?type=WASTE&from=2026-03-11&to=2026-03-11",
                manager, 200, businessId);
        JsonNode onTenth = getJson("/api/v1/businesses/{b}/reports/stock-movements?type=WASTE&from=2026-03-10&to=2026-03-10",
                manager, 200, businessId);

        assertThat(onEleventh.get("totalElements").asInt()).isEqualTo(1);
        assertThat(onTenth.get("totalElements").asInt()).isZero();
    }
}

package com.inventory.management.reporting;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportingIT extends InventoryFixtures {

    @Autowired
    private JdbcTemplate jdbc;

    private TestUser manager;
    private Long businessId;
    private Long beans;
    private Long milk;
    private Long sugar;
    private Long latte;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("report-manager");
        businessId = createBusiness(manager, "Report Cafe");
        beans = stockedItem(manager, businessId, "Coffee Beans", "g", "1000", "500");
        milk = stockedItem(manager, businessId, "Milk", "ml", "20000", "5000");
        sugar = stockedItem(manager, businessId, "Sugar", "g", "100", "50");
        latte = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Latte", "sellingPrice", "4.50",
                "ingredients", List.of(Map.of("inventoryId", beans, "quantity", "18", "unit", "g"),
                        Map.of("inventoryId", milk, "quantity", "200", "unit", "ml"))), 201, businessId)
                .get("id").asLong();
    }

    @Test
    void overviewLowAndOutOfStockReportsClassifyItems() throws Exception {
        stockOut(manager, businessId, beans, "600", null, "WASTE", 201); // 400 <= 500 -> low
        stockOut(manager, businessId, sugar, "100", null, "WASTE", 201); // 0 -> out

        JsonNode overview = getJson("/api/v1/businesses/{b}/reports/inventory-overview", manager, 200, businessId);
        assertThat(overview.get("totalItems").asInt()).isEqualTo(3);
        assertThat(overview.get("lowStock").asInt()).isEqualTo(1);
        assertThat(overview.get("outOfStock").asInt()).isEqualTo(1);
        assertThat(overview.get("inStock").asInt()).isEqualTo(1);
        assertThat(overview.get("items")).hasSize(3);

        JsonNode out = getJson("/api/v1/businesses/{b}/reports/out-of-stock", manager, 200, businessId);
        assertThat(out).hasSize(1);
        assertThat(out.get(0).get("productName").asText()).isEqualTo("Sugar");

        JsonNode low = getJson("/api/v1/businesses/{b}/inventory/low-stock", manager, 200, businessId);
        assertThat(low).extracting(n -> n.get("productName").asText()).containsExactly("Sugar", "Coffee Beans");
    }

    @Test
    void mostConsumedAndDailyConsumptionAggregateSales() throws Exception {
        sell(2);
        sell(3);

        JsonNode top = getJson("/api/v1/businesses/{b}/reports/most-consumed", manager, 200, businessId);
        assertThat(top).hasSize(2);
        assertThat(top.get(0).get("productName").asText()).isEqualTo("Milk");
        assertThat(top.get(0).get("totalConsumed").decimalValue()).isEqualByComparingTo("1000");
        assertThat(top.get(0).get("movementCount").asInt()).isEqualTo(2);
        assertThat(top.get(1).get("totalConsumed").decimalValue()).isEqualByComparingTo("90");

        JsonNode limited = getJson("/api/v1/businesses/{b}/reports/most-consumed?limit=1", manager, 200, businessId);
        assertThat(limited).hasSize(1);

        JsonNode consumption = getJson("/api/v1/businesses/{b}/reports/consumption/{i}", manager, 200, businessId, beans);
        assertThat(consumption.get("totalConsumed").decimalValue()).isEqualByComparingTo("90");
        assertThat(consumption.get("daily")).hasSize(1);
        assertThat(consumption.at("/daily/0/date").asText()).isEqualTo(LocalDate.now(ZoneId.of("Asia/Baku")).toString());
    }

    @Test
    void dateRangeFiltersOutOldConsumption() throws Exception {
        sell(1);
        jdbc.update("update stock_movement set created_at = created_at - interval '40 days' where business_id = ? "
                + "and movement_type = 'SALE'", businessId);

        assertThat(getJson("/api/v1/businesses/{b}/reports/most-consumed", manager, 200, businessId)).isEmpty();
        LocalDate old = LocalDate.now(ZoneOffset.UTC).minusDays(41);
        JsonNode wide = getJson("/api/v1/businesses/{b}/reports/most-consumed?from={f}&to={t}", manager, 200,
                businessId, old, old.plusDays(2));
        assertThat(wide).hasSize(2);

        getJson("/api/v1/businesses/{b}/reports/most-consumed?from=2026-02-01&to=2026-01-01", manager, 400, businessId);
    }

    @Test
    void salesSummaryAndMovementHistory() throws Exception {
        sell(2);
        sell(1);

        JsonNode summary = getJson("/api/v1/businesses/{b}/reports/sales-summary", manager, 200, businessId);
        assertThat(summary.get("salesCount").asInt()).isEqualTo(2);
        assertThat(summary.get("itemsSold").asInt()).isEqualTo(3);
        assertThat(summary.get("totalRevenue").decimalValue()).isEqualByComparingTo("13.50");
        assertThat(summary.get("daily")).hasSize(1);

        JsonNode sales = getJson("/api/v1/businesses/{b}/reports/stock-movements?type=SALE", manager, 200, businessId);
        assertThat(sales.get("totalElements").asInt()).isEqualTo(4); // 2 sales x 2 ingredients
        JsonNode all = getJson("/api/v1/businesses/{b}/reports/stock-movements", manager, 200, businessId);
        assertThat(all.get("totalElements").asInt()).isEqualTo(7);   // 3 initial + 4 sale movements
    }

    @Test
    void reportsAreIsolatedPerBusiness() throws Exception {
        sell(1);
        TestUser other = registerUser("report-other");
        Long otherBusiness = createBusiness(other, "Other Cafe");

        getJson("/api/v1/businesses/{b}/reports/inventory-overview", other, 403, businessId);
        getJson("/api/v1/businesses/{b}/reports/most-consumed", other, 403, businessId);
        getJson("/api/v1/businesses/{b}/reports/consumption/{i}", other, 404, otherBusiness, beans);
        assertThat(getJson("/api/v1/businesses/{b}/reports/most-consumed", other, 200, otherBusiness)).isEmpty();
        assertThat(getJson("/api/v1/businesses/{b}/reports/inventory-overview", other, 200, otherBusiness)
                .get("totalItems").asInt()).isZero();
    }

    private void sell(int quantity) throws Exception {
        postJson("/api/v1/businesses/{b}/sales", manager,
                Map.of("items", List.of(Map.of("recipeId", latte, "quantity", quantity))), 201, businessId);
    }
}

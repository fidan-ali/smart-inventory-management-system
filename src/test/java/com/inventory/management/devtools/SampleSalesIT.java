package com.inventory.management.devtools;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource(properties = "app.dev.sample-data.enabled=true")
class SampleSalesIT extends InventoryFixtures {

    private static final ZoneId BAKU = ZoneId.of("Asia/Baku");

    @Autowired
    private JdbcTemplate jdbc;

    private TestUser manager;
    private TestUser employee;
    private Long businessId;
    private Long beans;
    private Long milk;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("sample-manager");
        employee = registerUser("sample-employee");
        businessId = createBusiness(manager, "Sample Cafe " + System.nanoTime());
        addMember(manager, businessId, employee, "EMPLOYEE");
        beans = stockedItem(manager, businessId, "Coffee Beans", "g", "5000", "500");
        milk = stockedItem(manager, businessId, "Milk", "ml", "50000", "5000");
        postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Latte", "sellingPrice", "4.50", "ingredients",
                List.of(Map.of("inventoryId", beans, "quantity", "18", "unit", "g"),
                        Map.of("inventoryId", milk, "quantity", "200", "unit", "ml"))), 201, businessId);
        postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Espresso", "sellingPrice", "2.00", "ingredients",
                List.of(Map.of("inventoryId", beans, "quantity", "9", "unit", "g"))), 201, businessId);
    }

    @Test
    void generatesBackDatedFlaggedSalesWithAConsistentLedger() throws Exception {
        Instant before = Instant.now();

        JsonNode result = postJson("/api/v1/dev/businesses/{b}/sample-sales", manager, Map.of("days", 30, "seed", 42), 201,
                businessId);

        assertThat(result.get("sample").asBoolean()).isTrue();
        int salesCreated = result.get("salesCreated").asInt();
        assertThat(salesCreated).isGreaterThan(30);
        assertThat(result.get("restocks").asInt()).isGreaterThan(0);

        // sales are flagged, in the past, and spread over the period (not "now")
        List<Timestamp> saleTimes = jdbc.queryForList("select created_at from sale where business_id = ?", Timestamp.class,
                businessId);
        assertThat(saleTimes).hasSize(salesCreated);
        assertThat(jdbc.queryForObject("select count(*) from sale where business_id = ? and not sample", Integer.class,
                businessId)).isZero();
        assertThat(saleTimes).allSatisfy(t -> assertThat(t.toInstant()).isBefore(before));
        Set<LocalDate> days = saleTimes.stream().map(t -> t.toInstant().atZone(BAKU).toLocalDate()).collect(Collectors.toSet());
        assertThat(days.size()).isGreaterThanOrEqualTo(25);
        assertThat(days).allSatisfy(d -> assertThat(d).isBefore(LocalDate.now(BAKU)));

        // every generated movement is flagged; only the initial stock rows are not
        assertThat(jdbc.queryForObject("select count(*) from stock_movement where business_id = ? and not sample "
                + "and movement_type <> 'INITIAL_STOCK'", Integer.class, businessId)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from stock_movement where business_id = ? and sample "
                + "and (note is null or note not like 'SAMPLE%') and movement_type <> 'SALE'", Integer.class, businessId))
                .isZero();

        // the ledger is gap-free in time order and ends at the real current quantity
        for (Long inventoryId : List.of(beans, milk)) {
            List<BigDecimal[]> ledger = jdbc.query("select previous_quantity, new_quantity from stock_movement "
                    + "where inventory_id = ? order by created_at, id",
                    (rs, n) -> new BigDecimal[]{rs.getBigDecimal(1), rs.getBigDecimal(2)}, inventoryId);
            assertThat(ledger.size()).isGreaterThan(10);
            for (int i = 1; i < ledger.size(); i++) {
                assertThat(ledger.get(i)[0]).isEqualByComparingTo(ledger.get(i - 1)[1]);
            }
            BigDecimal current = jdbc.queryForObject("select current_quantity from inventory where id = ?", BigDecimal.class,
                    inventoryId);
            assertThat(ledger.get(ledger.size() - 1)[1]).isEqualByComparingTo(current);
            Instant trackedSince = jdbc.queryForObject("select created_at from inventory where id = ?", Timestamp.class,
                    inventoryId).toInstant();
            assertThat(trackedSince).isBefore(saleTimes.stream().map(Timestamp::toInstant).min(Instant::compareTo).orElseThrow());
        }

        // alerts raised while generating are discarded, so nothing misleading is left behind
        assertThat(jdbc.queryForObject("select count(*) from notification where business_id = ?", Integer.class, businessId))
                .isZero();

        // the public APIs show the flag and the history
        LocalDate from = LocalDate.now(BAKU).minusDays(31);
        JsonNode sales = getJson("/api/v1/businesses/{b}/sales?from={f}&to={t}&size=5", manager, 200, businessId, from,
                LocalDate.now(BAKU));
        assertThat(sales.at("/content/0/sample").asBoolean()).isTrue();
        JsonNode consumption = getJson("/api/v1/businesses/{b}/reports/consumption/{i}?from={f}&to={t}", manager, 200,
                businessId, beans, from, LocalDate.now(BAKU));
        assertThat(consumption.get("daily").size()).isGreaterThanOrEqualTo(25);
        assertThat(consumption.get("outOfStockDays")).allSatisfy(d ->
                assertThat(LocalDate.parse(d.asText())).isBetween(from, LocalDate.now(BAKU)));
    }

    @Test
    void sameSeedGivesTheSameData() throws Exception {
        TestUser other = registerUser("sample-other");
        Long otherBusiness = createBusiness(other, "Twin Cafe " + System.nanoTime());
        Long b2 = stockedItem(other, otherBusiness, "Coffee Beans", "g", "5000", "500");
        Long m2 = stockedItem(other, otherBusiness, "Milk", "ml", "50000", "5000");
        postJson("/api/v1/businesses/{b}/recipes", other, Map.of("name", "Latte", "ingredients",
                List.of(Map.of("inventoryId", b2, "quantity", "18", "unit", "g"),
                        Map.of("inventoryId", m2, "quantity", "200", "unit", "ml"))), 201, otherBusiness);
        postJson("/api/v1/businesses/{b}/recipes", other, Map.of("name", "Espresso", "ingredients",
                List.of(Map.of("inventoryId", b2, "quantity", "9", "unit", "g"))), 201, otherBusiness);

        JsonNode first = postJson("/api/v1/dev/businesses/{b}/sample-sales", manager, Map.of("days", 14, "seed", 7), 201, businessId);
        JsonNode second = postJson("/api/v1/dev/businesses/{b}/sample-sales", other, Map.of("days", 14, "seed", 7), 201, otherBusiness);

        assertThat(second.get("salesCreated").asInt()).isEqualTo(first.get("salesCreated").asInt());
        assertThat(second.get("simulatedStockOuts").asInt()).isEqualTo(first.get("simulatedStockOuts").asInt());
    }

    @Test
    void isRestrictedToManagersFreshBusinessesAndValidRequests() throws Exception {
        postJson("/api/v1/dev/businesses/{b}/sample-sales", employee, Map.of("days", 14), 403, businessId);
        postJson("/api/v1/dev/businesses/{b}/sample-sales", manager, Map.of("days", 3), 400, businessId);

        postJson("/api/v1/dev/businesses/{b}/sample-sales", manager, Map.of("days", 14), 201, businessId);
        JsonNode again = postJson("/api/v1/dev/businesses/{b}/sample-sales", manager, Map.of("days", 14), 409, businessId);
        assertThat(again.get("message").asText()).contains("fresh business");

        // a business with real activity is refused as well
        TestUser other = registerUser("sample-real");
        Long realBusiness = createBusiness(other, "Real Cafe " + System.nanoTime());
        Long item = stockedItem(other, realBusiness, "Sugar", "g", "100", "10");
        postJson("/api/v1/businesses/{b}/recipes", other, Map.of("name", "Sweet", "ingredients",
                List.of(Map.of("inventoryId", item, "quantity", "5", "unit", "g"))), 201, realBusiness);
        stockIn(other, realBusiness, item, "10", null, "PURCHASE", 201);
        postJson("/api/v1/dev/businesses/{b}/sample-sales", other, Map.of("days", 14), 409, realBusiness);

        TestUser outsider = registerUser("sample-outsider");
        postJson("/api/v1/dev/businesses/{b}/sample-sales", outsider, Map.of("days", 14), 403, businessId);
    }

    @Test
    void needsAnActiveRecipe() throws Exception {
        TestUser other = registerUser("sample-norecipe");
        Long emptyBusiness = createBusiness(other, "No Recipe Cafe " + System.nanoTime());

        JsonNode error = postJson("/api/v1/dev/businesses/{b}/sample-sales", other, Map.of("days", 14), 422, emptyBusiness);

        assertThat(error.get("message").asText()).contains("recipe");
    }
}

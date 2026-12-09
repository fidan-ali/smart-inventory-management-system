package com.inventory.management.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.inventory.InventoryService;
import com.inventory.management.inventory.MovementType;
import com.inventory.management.inventory.dto.StockChangeRequest;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationIT extends InventoryFixtures {

    @Autowired
    private InventoryService inventoryService;

    private TestUser manager;
    private TestUser employee;
    private Long businessId;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("notif-manager");
        employee = registerUser("notif-employee");
        businessId = createBusiness(manager, "Notification Cafe");
        addMember(manager, businessId, employee, "EMPLOYEE");
    }

    @Test
    void alertsAreRaisedOnlyOnTransitionsAndNeverDuplicated() throws Exception {
        Long beans = stockedItem(manager, businessId, "Coffee Beans", "g", "1000", "500");
        assertThat(types()).isEmpty();

        stockOut(employee, businessId, beans, "600", null, "WASTE", 201);   // 400 -> LOW_STOCK
        stockOut(employee, businessId, beans, "100", null, "WASTE", 201);   // 300, still low: no duplicate
        assertThat(types()).containsExactly("LOW_STOCK");

        stockIn(employee, businessId, beans, "1000", null, "PURCHASE", 201); // 1300 -> restored
        assertThat(types()).containsExactly("LOW_STOCK", "STOCK_RESTORED");

        stockOut(employee, businessId, beans, "900", null, "WASTE", 201);   // 400 -> low again, new alert
        stockOut(employee, businessId, beans, "400", null, "WASTE", 201);   // 0 -> out of stock
        assertThat(types()).containsExactly("LOW_STOCK", "STOCK_RESTORED", "LOW_STOCK", "OUT_OF_STOCK");

        JsonNode low = notifications(manager).get("content").get(0);
        assertThat(low.get("title").asText()).contains("LOW STOCK");
        assertThat(low.get("message").asText()).contains("Business: Notification Cafe")
                .contains("Product: Coffee Beans").contains("Remaining stock: 400 g")
                .contains("Minimum required: 500 g").contains("Please restock this product.");
    }

    @Test
    void restockingOnlyPartiallyAfterOutOfStockDoesNotRaiseSecondLowAlert() throws Exception {
        Long milk = stockedItem(manager, businessId, "Milk", "ml", "1000", "500");
        stockOut(employee, businessId, milk, "1000", null, "WASTE", 201);   // OUT_OF_STOCK
        stockIn(employee, businessId, milk, "300", null, "PURCHASE", 201);  // still below threshold

        assertThat(types()).containsExactly("OUT_OF_STOCK");
    }

    @Test
    void raisingThresholdAboveCurrentStockTriggersAlert() throws Exception {
        Long sugar = stockedItem(manager, businessId, "Sugar", "g", "800", "500");

        putJson("/api/v1/businesses/{b}/inventory/{i}/threshold", manager,
                Map.of("minimumStockThreshold", "1000"), 200, businessId, sugar);
        putJson("/api/v1/businesses/{b}/inventory/{i}/threshold", manager,
                Map.of("minimumStockThreshold", "900"), 200, businessId, sugar);

        assertThat(types()).containsExactly("LOW_STOCK");
    }

    @Test
    void saleThatDropsStockBelowThresholdNotifiesAndFailedSaleDoesNot() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "540", "500");
        Long latte = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Latte", "ingredients",
                List.of(Map.of("inventoryId", beans, "quantity", "18", "unit", "g"))), 201, businessId)
                .get("id").asLong();

        postJson("/api/v1/businesses/{b}/sales", employee,
                Map.of("items", List.of(Map.of("recipeId", latte, "quantity", 100))), 409, businessId);
        assertThat(types()).isEmpty(); // rolled back sale left no alert behind

        postJson("/api/v1/businesses/{b}/sales", employee,
                Map.of("items", List.of(Map.of("recipeId", latte, "quantity", 3))), 201, businessId); // 486 g
        assertThat(types()).containsExactly("LOW_STOCK");
    }

    @Test
    void concurrentDeductionsCrossingThresholdProduceExactlyOneLowAlert() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "1000", "500");
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                inventoryService.removeStock(businessId, beans, manager.id(),
                        new StockChangeRequest(new BigDecimal("100"), null, MovementType.WASTE, null));
                return null;
            }));
        }
        start.countDown();
        for (Future<?> future : futures) {
            future.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(inventory(manager, businessId, beans).get("currentQuantity").decimalValue()).isEqualByComparingTo("0");
        assertThat(types()).containsExactly("LOW_STOCK", "OUT_OF_STOCK");
    }

    @Test
    void notificationsCanBeReadCountedAndMarkedAsRead() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "1000", "500");
        Long milk = stockedItem(manager, businessId, "Milk", "ml", "1000", "500");
        stockOut(manager, businessId, beans, "600", null, "WASTE", 201);
        stockOut(manager, businessId, milk, "600", null, "WASTE", 201);

        assertThat(getJson("/api/v1/businesses/{b}/notifications/unread-count", employee, 200, businessId)
                .get("unread").asInt()).isEqualTo(2);

        Long first = notifications(employee).at("/content/0/id").asLong();
        JsonNode read = patchJson("/api/v1/businesses/{b}/notifications/{n}/read", employee, null, 200, businessId, first);
        assertThat(read.get("read").asBoolean()).isTrue();
        assertThat(getJson("/api/v1/businesses/{b}/notifications/unread-count", employee, 200, businessId)
                .get("unread").asInt()).isEqualTo(1);
        assertThat(getJson("/api/v1/businesses/{b}/notifications?unreadOnly=true", employee, 200, businessId)
                .get("totalElements").asInt()).isEqualTo(1);

        assertThat(postJson("/api/v1/businesses/{b}/notifications/read-all", employee, null, 200, businessId)
                .get("updated").asInt()).isEqualTo(1);
        assertThat(getJson("/api/v1/businesses/{b}/notifications/unread-count", employee, 200, businessId)
                .get("unread").asInt()).isZero();
    }

    @Test
    void notificationsAreIsolatedBetweenBusinesses() throws Exception {
        Long beans = stockedItem(manager, businessId, "Beans", "g", "1000", "500");
        stockOut(manager, businessId, beans, "600", null, "WASTE", 201);
        Long notificationId = notifications(manager).at("/content/0/id").asLong();

        TestUser otherManager = registerUser("other-notif");
        Long otherBusiness = createBusiness(otherManager, "Other Cafe");

        assertThat(notifications(otherManager, otherBusiness).get("content")).isEmpty();
        getJson("/api/v1/businesses/{b}/notifications", otherManager, 403, businessId);
        getJson("/api/v1/businesses/{b}/notifications/unread-count", otherManager, 403, businessId);
        patchJson("/api/v1/businesses/{b}/notifications/{n}/read", otherManager, null, 403, businessId, notificationId);
        // a member of another business cannot mark this business's notification via their own business path
        patchJson("/api/v1/businesses/{b}/notifications/{n}/read", otherManager, null, 404, otherBusiness,
                notificationId);
    }

    // ------------------------------------------------------------------ helpers

    private JsonNode notifications(TestUser user) throws Exception {
        return notifications(user, businessId);
    }

    private JsonNode notifications(TestUser user, Long business) throws Exception {
        return getJson("/api/v1/businesses/{b}/notifications?sort=id,asc&size=100", user, 200, business);
    }

    private List<String> types() throws Exception {
        List<String> types = new ArrayList<>();
        notifications(manager).get("content").forEach(n -> types.add(n.get("type").asText()));
        return types;
    }
}

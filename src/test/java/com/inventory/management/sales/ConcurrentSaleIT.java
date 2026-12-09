package com.inventory.management.sales;

import com.inventory.management.common.exception.InsufficientStockException;
import com.inventory.management.sales.dto.CreateSaleRequest;
import com.inventory.management.sales.dto.SaleLineRequest;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fires many simultaneous sales at an ingredient that only has stock for a fraction of them and
 * verifies that exactly the affordable number succeed, nothing is oversold and every successful
 * sale left a consistent movement trail.
 */
class ConcurrentSaleIT extends InventoryFixtures {

    private static final int THREADS = 16;
    private static final int AFFORDABLE_SALES = 10;

    @Autowired
    private SaleService saleService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void concurrentSalesNeverOversellOrLoseUpdates() throws Exception {
        TestUser manager = registerUser("concurrency-manager");
        Long businessId = createBusiness(manager, "Busy Cafe");
        // 180 g of beans = exactly 10 lattes at 18 g each; milk is plentiful
        Long beans = stockedItem(manager, businessId, "Coffee Beans", "g", "180", "50");
        Long milk = stockedItem(manager, businessId, "Milk", "ml", "100000", "1000");
        Long latte = postJson("/api/v1/businesses/{b}/recipes", manager, Map.of("name", "Latte", "ingredients",
                List.of(Map.of("inventoryId", beans, "quantity", "18", "unit", "g"),
                        Map.of("inventoryId", milk, "quantity", "200", "unit", "ml"))), 201, businessId)
                .get("id").asLong();

        CreateSaleRequest oneLatte = new CreateSaleRequest(List.of(new SaleLineRequest(latte, 1)), null);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    saleService.recordSale(businessId, manager.id(), oneLatte);
                    succeeded.incrementAndGet();
                } catch (InsufficientStockException e) {
                    rejected.incrementAndGet();
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> future : futures) {
            future.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(succeeded.get()).isEqualTo(AFFORDABLE_SALES);
        assertThat(rejected.get()).isEqualTo(THREADS - AFFORDABLE_SALES);

        BigDecimal remainingBeans = jdbc.queryForObject("select current_quantity from inventory where id = ?",
                BigDecimal.class, beans);
        BigDecimal remainingMilk = jdbc.queryForObject("select current_quantity from inventory where id = ?",
                BigDecimal.class, milk);
        assertThat(remainingBeans).isEqualByComparingTo("0");
        assertThat(remainingMilk).isEqualByComparingTo(String.valueOf(100000 - AFFORDABLE_SALES * 200));

        Integer sales = jdbc.queryForObject("select count(*) from sale where business_id = ?", Integer.class,
                businessId);
        Integer saleMovements = jdbc.queryForObject(
                "select count(*) from stock_movement where inventory_id = ? and movement_type = 'SALE'",
                Integer.class, beans);
        assertThat(sales).isEqualTo(AFFORDABLE_SALES);
        assertThat(saleMovements).isEqualTo(AFFORDABLE_SALES);

        // the ledger is gap-free: each movement starts where the previous one ended
        List<BigDecimal[]> ledger = jdbc.query(
                "select previous_quantity, new_quantity from stock_movement where inventory_id = ? order by id",
                (rs, n) -> new BigDecimal[]{rs.getBigDecimal(1), rs.getBigDecimal(2)}, beans);
        for (int i = 1; i < ledger.size(); i++) {
            assertThat(ledger.get(i)[0]).isEqualByComparingTo(ledger.get(i - 1)[1]);
        }
    }
}

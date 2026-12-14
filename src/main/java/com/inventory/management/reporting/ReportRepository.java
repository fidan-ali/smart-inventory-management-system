package com.inventory.management.reporting;

import com.inventory.management.inventory.StockMovement;
import com.inventory.management.reporting.dto.ConsumptionEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Read-only aggregate queries over the stock ledger and sales. All of them are single
 * statements grouped in the database, so cost does not grow with the number of rows returned.
 * "Consumption" means stock leaving through sales (SALE movements).
 */
public interface ReportRepository extends JpaRepository<StockMovement, Long> {

    @Query("""
            select new com.inventory.management.reporting.dto.ConsumptionEntry(
                i.id, p.name, i.unit, sum(-m.quantity), count(m))
            from StockMovement m join m.inventory i join i.product p
            where m.businessId = :businessId and m.movementType = com.inventory.management.inventory.MovementType.SALE
              and m.createdAt >= :from and m.createdAt < :toExclusive
            group by i.id, p.name, i.unit
            order by sum(-m.quantity) desc, p.name
            """)
    List<ConsumptionEntry> mostConsumed(Long businessId, Instant from, Instant toExclusive, Pageable pageable);

    interface DayTotal {
        LocalDate getDay();

        BigDecimal getTotal();
    }

    @Query(value = """
            select cast(m.created_at at time zone :zone as date) as day, sum(-m.quantity) as total
            from stock_movement m
            where m.business_id = :businessId and m.inventory_id = :inventoryId and m.movement_type = 'SALE'
              and m.created_at >= :from and m.created_at < :toExclusive
            group by 1 order by 1
            """, nativeQuery = true)
    List<DayTotal> dailyConsumption(Long businessId, Long inventoryId, Instant from, Instant toExclusive, String zone);

    interface DaySales {
        LocalDate getDay();

        long getSalesCount();

        BigDecimal getRevenue();
    }

    @Query(value = """
            select cast(s.created_at at time zone :zone as date) as day, count(*) as salesCount,
                   coalesce(sum(s.total_amount), 0) as revenue
            from sale s
            where s.business_id = :businessId and s.created_at >= :from and s.created_at < :toExclusive
            group by 1 order by 1
            """, nativeQuery = true)
    List<DaySales> dailySales(Long businessId, Instant from, Instant toExclusive, String zone);

    @Query(value = """
            select coalesce(sum(si.quantity), 0)
            from sale_item si join sale s on s.id = si.sale_id
            where s.business_id = :businessId and s.created_at >= :from and s.created_at < :toExclusive
            """, nativeQuery = true)
    long itemsSold(Long businessId, Instant from, Instant toExclusive);

    /** Ledger balances of one item up to the end of a range, oldest first (see {@link OutOfStockDaysCalculator}). */
    @Query("""
            select new com.inventory.management.reporting.BalancePoint(m.createdAt, m.newQuantity)
            from StockMovement m
            where m.businessId = :businessId and m.inventory.id = :inventoryId and m.createdAt < :toExclusive
            order by m.createdAt, m.id
            """)
    List<BalancePoint> balanceHistory(Long businessId, Long inventoryId, Instant toExclusive);
}

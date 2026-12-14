package com.inventory.management.reporting;

import com.inventory.management.common.web.DateRange;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Derives from the stock ledger the calendar days (in the business's time zone) on which an item was out of
 * stock at any moment. Used by demand forecasting, because a day with no sales at zero stock does not mean
 * zero demand.
 * <p>
 * An item is out of stock from a ledger entry that leaves a balance of 0 until the next entry. Items that
 * never had a ledger entry and have no stock are out of stock since they started being tracked.
 */
public final class OutOfStockDaysCalculator {

    private OutOfStockDaysCalculator() {
    }

    /**
     * @param points          ledger balances in chronological order, all before the end of the range
     * @param currentQuantity current stock, used only when there are no ledger entries
     * @param trackedSince    when stock tracking started
     * @param now             current instant; time in the future is never reported
     */
    public static List<LocalDate> calculate(List<BalancePoint> points, BigDecimal currentQuantity,
                                            Instant trackedSince, DateRange range, Instant now) {
        Instant rangeEnd = range.toExclusive().isBefore(now) ? range.toExclusive() : now;
        List<Instant[]> intervals = new ArrayList<>();
        if (points.isEmpty()) {
            if (currentQuantity.signum() <= 0) {
                intervals.add(new Instant[]{trackedSince, rangeEnd});
            }
        } else {
            for (int i = 0; i < points.size(); i++) {
                if (points.get(i).balance().signum() <= 0) {
                    Instant end = i + 1 < points.size() ? points.get(i + 1).at() : rangeEnd;
                    intervals.add(new Instant[]{points.get(i).at(), end});
                }
            }
        }
        ZoneId zone = range.zone();
        TreeSet<LocalDate> days = new TreeSet<>();
        for (Instant[] interval : intervals) {
            Instant start = interval[0].isBefore(range.from()) ? range.from() : interval[0];
            Instant end = interval[1].isAfter(rangeEnd) ? rangeEnd : interval[1];
            if (!start.isBefore(end)) {
                continue;
            }
            LocalDate last = end.minusNanos(1).atZone(zone).toLocalDate();
            for (LocalDate day = start.atZone(zone).toLocalDate(); !day.isAfter(last); day = day.plusDays(1)) {
                days.add(day);
            }
        }
        return List.copyOf(days);
    }
}

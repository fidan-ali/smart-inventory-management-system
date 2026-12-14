package com.inventory.management.reporting;

import com.inventory.management.common.web.DateRange;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OutOfStockDaysCalculatorTest {

    private static final ZoneId BAKU = ZoneId.of("Asia/Baku"); // UTC+4, no DST
    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final DateRange march = DateRange.of(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31), BAKU, CLOCK);

    private static BalancePoint point(String instant, String balance) {
        return new BalancePoint(Instant.parse(instant), new BigDecimal(balance));
    }

    @Test
    void zeroStockPeriodCrossingLocalMidnightCountsBothLocalDays() {
        // 23:30 Baku on 10 March until 09:00 Baku on 11 March
        var points = List.of(point("2026-03-01T10:00:00Z", "100"), point("2026-03-10T19:30:00Z", "0"),
                point("2026-03-11T05:00:00Z", "50"));

        assertThat(OutOfStockDaysCalculator.calculate(points, new BigDecimal("50"), Instant.parse("2026-03-01T10:00:00Z"),
                march, NOW)).containsExactly(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 11));
    }

    @Test
    void sameMomentsInUtcFallOnOneDayOnly() {
        DateRange utc = DateRange.of(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31), ZoneOffset.UTC, CLOCK);
        var points = List.of(point("2026-03-10T19:30:00Z", "0"), point("2026-03-10T21:00:00Z", "50"));

        assertThat(OutOfStockDaysCalculator.calculate(points, new BigDecimal("50"), Instant.parse("2026-03-01T00:00:00Z"),
                utc, NOW)).containsExactly(LocalDate.of(2026, 3, 10));
    }

    @Test
    void itemWithPositiveStockThroughoutHasNoOutOfStockDays() {
        var points = List.of(point("2026-03-01T10:00:00Z", "100"), point("2026-03-05T10:00:00Z", "40"));

        assertThat(OutOfStockDaysCalculator.calculate(points, new BigDecimal("40"), Instant.parse("2026-03-01T10:00:00Z"),
                march, NOW)).isEmpty();
    }

    @Test
    void stockOutThatStartedBeforeTheRangeAndContinuesIsCountedFromTheRangeStart() {
        var points = List.of(point("2026-02-20T10:00:00Z", "0"), point("2026-03-03T08:00:00Z", "30"));

        assertThat(OutOfStockDaysCalculator.calculate(points, new BigDecimal("30"), Instant.parse("2026-02-01T00:00:00Z"),
                march, NOW)).containsExactly(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 3));
    }

    @Test
    void openEndedStockOutIsClampedToNowAndToTheEndOfTheRange() {
        var points = List.of(point("2026-03-29T10:00:00Z", "0"));

        assertThat(OutOfStockDaysCalculator.calculate(points, BigDecimal.ZERO, Instant.parse("2026-03-01T00:00:00Z"),
                march, NOW)).containsExactly(LocalDate.of(2026, 3, 29), LocalDate.of(2026, 3, 30), LocalDate.of(2026, 3, 31));

        DateRange december = DateRange.of(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 31), BAKU, CLOCK);
        var open = List.of(point("2026-11-30T10:00:00Z", "0"));
        // "now" is 1 December 16:00 Baku, so later days are never reported
        assertThat(OutOfStockDaysCalculator.calculate(open, BigDecimal.ZERO, Instant.parse("2026-01-01T00:00:00Z"),
                december, NOW)).containsExactly(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1));
    }

    @Test
    void itemWithoutLedgerEntriesIsOutOfStockOnlyIfItHasNoStock() {
        Instant trackedSince = Instant.parse("2026-03-28T10:00:00Z");

        assertThat(OutOfStockDaysCalculator.calculate(List.of(), BigDecimal.ZERO, trackedSince, march, NOW))
                .containsExactly(LocalDate.of(2026, 3, 28), LocalDate.of(2026, 3, 29), LocalDate.of(2026, 3, 30),
                        LocalDate.of(2026, 3, 31));
        assertThat(OutOfStockDaysCalculator.calculate(List.of(), new BigDecimal("5"), trackedSince, march, NOW)).isEmpty();
    }
}

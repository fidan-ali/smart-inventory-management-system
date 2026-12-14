package com.inventory.management.common.web;

import com.inventory.management.common.exception.BadRequestException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Inclusive range of calendar days in a business's time zone, converted to the half-open instant range
 * [from 00:00, to+1 00:00) used by queries. Timestamps are stored in UTC; the zone only decides where a day
 * starts and ends, so a café in UTC+4 sees its trading day as one report day.
 */
public record DateRange(Instant from, Instant toExclusive, ZoneId zone) {

    public static final int DEFAULT_DAYS = 30;
    public static final int MAX_DAYS = 366;

    public static DateRange of(LocalDate from, LocalDate to, ZoneId zone, Clock clock) {
        LocalDate end = to != null ? to : LocalDate.now(clock.withZone(zone));
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS - 1L);
        if (start.isAfter(end)) {
            throw new BadRequestException("'from' must not be after 'to'");
        }
        if (start.plusDays(MAX_DAYS).isBefore(end)) {
            throw new BadRequestException("Date range must not exceed " + MAX_DAYS + " days");
        }
        return new DateRange(start.atStartOfDay(zone).toInstant(), end.plusDays(1).atStartOfDay(zone).toInstant(),
                zone);
    }

    /** First calendar day of the range in the range's zone. */
    public LocalDate firstDay() {
        return from.atZone(zone).toLocalDate();
    }

    /** Last calendar day (inclusive) of the range in the range's zone. */
    public LocalDate lastDay() {
        return toExclusive.minusNanos(1).atZone(zone).toLocalDate();
    }
}

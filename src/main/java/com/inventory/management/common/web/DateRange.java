package com.inventory.management.common.web;

import com.inventory.management.common.exception.BadRequestException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Inclusive date range expressed in UTC calendar days; converted to a half-open instant range
 * [from 00:00, to+1 00:00) for queries.
 */
public record DateRange(Instant from, Instant toExclusive) {

    public static final int DEFAULT_DAYS = 30;
    public static final int MAX_DAYS = 366;

    public static DateRange of(LocalDate from, LocalDate to, Clock clock) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS - 1L);
        if (start.isAfter(end)) {
            throw new BadRequestException("'from' must not be after 'to'");
        }
        if (start.plusDays(MAX_DAYS).isBefore(end)) {
            throw new BadRequestException("Date range must not exceed " + MAX_DAYS + " days");
        }
        return new DateRange(start.atStartOfDay().toInstant(ZoneOffset.UTC),
                end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));
    }
}

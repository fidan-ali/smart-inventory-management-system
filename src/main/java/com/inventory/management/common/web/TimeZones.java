package com.inventory.management.common.web;

import com.inventory.management.common.exception.BadRequestException;

import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Validation and defaults for business time zones (IANA ids such as {@code Asia/Baku}, or {@code UTC}).
 */
public final class TimeZones {

    /** Default for new businesses: the cafes this platform targets are in UTC+4 (Azerbaijan has no DST). */
    public static final String DEFAULT = "Asia/Baku";

    private TimeZones() {
    }

    /** Parses a user-supplied zone id; {@code null} or blank yields the default. */
    public static ZoneId parse(String value) {
        if (value == null || value.isBlank()) {
            return ZoneId.of(DEFAULT);
        }
        try {
            return ZoneId.of(value.trim());
        } catch (DateTimeException e) {
            throw new BadRequestException("Unknown time zone '" + value + "'. Use an IANA id such as Asia/Baku or UTC");
        }
    }
}

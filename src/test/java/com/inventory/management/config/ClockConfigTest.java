package com.inventory.management.config;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ClockConfigTest {

    @Test
    void timestampsAreTruncatedToMicrosecondsLikeTheDatabase() {
        Clock nanosecondClock = Clock.fixed(Instant.parse("2026-12-14T06:19:51.324796212Z"), ZoneOffset.UTC);

        Instant instant = ClockConfig.databaseResolution(nanosecondClock).instant();

        assertThat(instant).isEqualTo(Instant.parse("2026-12-14T06:19:51.324796Z"));
    }

    @Test
    void theClockBeanNeverReportsSubMicrosecondPrecision() {
        Clock clock = new ClockConfig().clock();

        for (int i = 0; i < 1000; i++) {
            assertThat(clock.instant().getNano() % 1000).isZero();
        }
        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    }
}

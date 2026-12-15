package com.inventory.management.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration
public class ClockConfig {

    private static final Duration DATABASE_RESOLUTION = Duration.ofNanos(1_000);

    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return databaseResolution(Clock.systemUTC());
    }

    /**
     * PostgreSQL stores timestamps with microsecond precision, while the system clock on Linux reports
     * nanoseconds (macOS reports microseconds). Truncating to microseconds makes a timestamp look the same
     * when it is created and when it is read back from the database.
     */
    static Clock databaseResolution(Clock base) {
        return Clock.tick(base, DATABASE_RESOLUTION);
    }
}

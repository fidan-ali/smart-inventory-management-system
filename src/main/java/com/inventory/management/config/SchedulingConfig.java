package com.inventory.management.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Background jobs (outbox processing, Telegram delivery) are enabled by default and
 * can be switched off with {@code app.scheduling.enabled=false} (used by integration tests,
 * which drive the processors explicitly for deterministic assertions).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}

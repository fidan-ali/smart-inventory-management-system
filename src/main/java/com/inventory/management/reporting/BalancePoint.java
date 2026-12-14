package com.inventory.management.reporting;

import java.math.BigDecimal;
import java.time.Instant;

/** Stock balance of one inventory item right after a ledger entry. */
public record BalancePoint(Instant at, BigDecimal balance) {
}

package com.inventory.management.reporting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyConsumption(LocalDate date, BigDecimal consumed) {
}

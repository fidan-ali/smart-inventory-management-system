package com.inventory.management.reporting.dto;

import com.inventory.management.common.unit.MeasurementUnit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ProductConsumptionResponse(Long inventoryId, String productName, MeasurementUnit unit, LocalDate from,
                                         LocalDate to, String timeZone, BigDecimal totalConsumed,
                                         List<DailyConsumption> daily, List<LocalDate> outOfStockDays) {
}

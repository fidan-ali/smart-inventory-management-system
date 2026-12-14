package com.inventory.management.reporting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SalesSummaryResponse(LocalDate from, LocalDate to, String timeZone, long salesCount, long itemsSold,
                                   BigDecimal totalRevenue, List<DailySales> daily) {

    public record DailySales(LocalDate date, long salesCount, BigDecimal revenue) {
    }
}

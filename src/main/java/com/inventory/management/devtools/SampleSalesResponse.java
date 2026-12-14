package com.inventory.management.devtools;

import java.time.LocalDate;

public record SampleSalesResponse(boolean sample, LocalDate from, LocalDate to, String timeZone, int days,
                                  int salesCreated, int restocks, int simulatedStockOuts, int unmetSales) {
}

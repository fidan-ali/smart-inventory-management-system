package com.inventory.management.sales.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SaleResponse(
        Long id,
        Long soldBy,
        BigDecimal totalAmount,
        String note,
        boolean sample,
        Instant createdAt,
        List<SaleItemResponse> items,
        List<IngredientDeductionResponse> deductions) {
}

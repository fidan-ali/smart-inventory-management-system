package com.inventory.management.sales.dto;

import java.math.BigDecimal;

public record SaleItemResponse(Long id, Long recipeId, String recipeName, int quantity, BigDecimal unitPrice,
                               BigDecimal lineTotal) {
}

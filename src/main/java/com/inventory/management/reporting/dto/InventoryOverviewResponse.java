package com.inventory.management.reporting.dto;

import com.inventory.management.inventory.dto.InventoryResponse;

import java.util.List;

public record InventoryOverviewResponse(long totalItems, long inStock, long lowStock, long outOfStock,
                                        List<InventoryResponse> items) {
}

package com.inventory.management.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateSaleRequest(
        @NotEmpty @Size(max = 50) List<@Valid SaleLineRequest> items,
        @Size(max = 500) String note) {
}

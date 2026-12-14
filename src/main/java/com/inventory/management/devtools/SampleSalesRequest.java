package com.inventory.management.devtools;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * @param days how many past days to generate, ending yesterday (default 90)
 * @param seed random seed for reproducible data (default: the business id)
 */
public record SampleSalesRequest(@Min(7) @Max(365) Integer days, Long seed) {
}

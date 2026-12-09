package com.inventory.management.inventory;

import java.util.EnumSet;
import java.util.Set;

public enum MovementType {
    INITIAL_STOCK,
    PURCHASE,
    SALE,
    MANUAL_ADJUSTMENT,
    WASTE,
    RETURN;

    /** Movement types that can be recorded manually to increase stock. */
    public static final Set<MovementType> STOCK_IN = EnumSet.of(PURCHASE, RETURN, MANUAL_ADJUSTMENT);

    /** Movement types that can be recorded manually to decrease stock. */
    public static final Set<MovementType> STOCK_OUT = EnumSet.of(WASTE, MANUAL_ADJUSTMENT);
}

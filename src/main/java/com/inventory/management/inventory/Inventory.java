package com.inventory.management.inventory;

import com.inventory.management.common.entity.AuditableEntity;
import com.inventory.management.common.unit.MeasurementUnit;
import com.inventory.management.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Stock of one product owned by one business. Quantities are always stored in the product's
 * base unit ({@link #unit}); requests in other compatible units are converted on the way in.
 * <p>
 * {@link #currentQuantity} must only be changed through {@link StockLedger}, which records a
 * movement for every change and runs under a pessimistic row lock.
 */
@Getter
@Entity
@Table(name = "inventory")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false, updatable = false)
    private Long businessId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Setter(AccessLevel.PACKAGE)
    @Column(name = "current_quantity", nullable = false, precision = 19, scale = 4)
    private BigDecimal currentQuantity;

    @Setter
    @Column(name = "minimum_stock_threshold", nullable = false, precision = 19, scale = 4)
    private BigDecimal minimumStockThreshold;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MeasurementUnit unit;

    /**
     * Last stock status for which alerts were raised. Used to emit notifications only on
     * state transitions (no duplicate LOW_STOCK alerts while stock stays low).
     */
    @Setter(AccessLevel.PACKAGE)
    @Enumerated(EnumType.STRING)
    @Column(name = "alert_state", nullable = false)
    private StockStatus alertState;

    public Inventory(Long businessId, Product product, BigDecimal minimumStockThreshold) {
        this.businessId = businessId;
        this.product = product;
        this.unit = product.getBaseUnit();
        this.currentQuantity = BigDecimal.ZERO.setScale(4);
        this.minimumStockThreshold = minimumStockThreshold;
        this.alertState = StockStatus.IN_STOCK;
    }

    public StockStatus currentStatus() {
        return StockStatus.evaluate(currentQuantity, minimumStockThreshold);
    }
}

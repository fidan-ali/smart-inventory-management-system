package com.inventory.management.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable ledger entry. {@code quantity} is the signed change (negative for deductions),
 * so that {@code newQuantity = previousQuantity + quantity} always holds (enforced by a DB check).
 */
@Getter
@Entity
@Table(name = "stock_movement")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false, updatable = false)
    private Long businessId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_id", nullable = false, updatable = false)
    private Inventory inventory;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, updatable = false)
    private MovementType movementType;

    @Column(nullable = false, updatable = false, precision = 19, scale = 4)
    private BigDecimal quantity;

    @Column(name = "previous_quantity", nullable = false, updatable = false, precision = 19, scale = 4)
    private BigDecimal previousQuantity;

    @Column(name = "new_quantity", nullable = false, updatable = false, precision = 19, scale = 4)
    private BigDecimal newQuantity;

    @Column(name = "reference_id", updatable = false)
    private Long referenceId;

    @Column(updatable = false)
    private String note;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    /** True only for rows created by the development-only sample data tool. */
    @Column(nullable = false, updatable = false)
    private boolean sample;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    StockMovement(Inventory inventory, MovementType movementType, BigDecimal quantity, BigDecimal previousQuantity,
                  BigDecimal newQuantity, Long referenceId, String note, Long createdBy) {
        this.businessId = inventory.getBusinessId();
        this.inventory = inventory;
        this.movementType = movementType;
        this.quantity = quantity;
        this.previousQuantity = previousQuantity;
        this.newQuantity = newQuantity;
        this.referenceId = referenceId;
        this.note = note;
        this.createdBy = createdBy;
    }
}

package com.inventory.management.sales;

import com.inventory.management.recipe.Recipe;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * One sold recipe line. Name and price are snapshotted at sale time so later recipe edits do
 * not rewrite history.
 */
@Getter
@Entity
@Table(name = "sale_item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SaleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter(AccessLevel.PACKAGE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id", nullable = false, updatable = false)
    private Sale sale;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false, updatable = false)
    private Recipe recipe;

    @Column(name = "recipe_name", nullable = false, updatable = false)
    private String recipeName;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "unit_price", precision = 19, scale = 2, updatable = false)
    private BigDecimal unitPrice;

    @Column(name = "line_total", precision = 19, scale = 2, updatable = false)
    private BigDecimal lineTotal;

    SaleItem(Recipe recipe, int quantity) {
        this.recipe = recipe;
        this.recipeName = recipe.getName();
        this.quantity = quantity;
        this.unitPrice = recipe.getSellingPrice();
        this.lineTotal = unitPrice == null ? null : unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}

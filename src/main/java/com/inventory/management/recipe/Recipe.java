package com.inventory.management.recipe;

import com.inventory.management.common.entity.AuditableEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A sellable menu item (e.g. Latte) composed of inventory ingredients.
 */
@Getter
@Setter
@Entity
@Table(name = "recipe")
@NoArgsConstructor
public class Recipe extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false, updatable = false)
    private Long businessId;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "selling_price", precision = 19, scale = 2)
    private BigDecimal sellingPrice;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<RecipeItem> items = new ArrayList<>();

    public Recipe(Long businessId, String name, String description, BigDecimal sellingPrice) {
        this.businessId = businessId;
        this.name = name;
        this.description = description;
        this.sellingPrice = sellingPrice;
    }

    public void addItem(RecipeItem item) {
        item.setRecipe(this);
        items.add(item);
    }

    public boolean removeItem(Long itemId) {
        return items.removeIf(item -> item.getId() != null && item.getId().equals(itemId));
    }

    public Optional<RecipeItem> findItem(Long itemId) {
        return items.stream().filter(item -> itemId.equals(item.getId())).findFirst();
    }

    public boolean containsInventory(Long inventoryId) {
        return items.stream().anyMatch(item -> item.getInventory().getId().equals(inventoryId));
    }
}

package com.inventory.management.sales;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {

    boolean existsByRecipeId(Long recipeId);
}

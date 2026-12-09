package com.inventory.management.recipe;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

    @EntityGraph(attributePaths = {"items"})
    Optional<Recipe> findWithItemsByIdAndBusinessId(Long id, Long businessId);

    /** Loads recipes with their items (but not the inventory rows, which the caller locks). */
    @EntityGraph(attributePaths = {"items"})
    @Query("select r from Recipe r where r.businessId = :businessId and r.id in :ids")
    List<Recipe> findAllWithItems(Long businessId, Collection<Long> ids);

    @Query("select r from Recipe r where r.businessId = :businessId and (:activeOnly = false or r.active = true)")
    Page<Recipe> findPage(Long businessId, boolean activeOnly, Pageable pageable);

    boolean existsByBusinessIdAndNameIgnoreCase(Long businessId, String name);

    boolean existsByBusinessIdAndNameIgnoreCaseAndIdNot(Long businessId, String name, Long id);
}

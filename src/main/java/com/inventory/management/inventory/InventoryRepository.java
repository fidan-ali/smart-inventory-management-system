package com.inventory.management.inventory;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByIdAndBusinessId(Long id, Long businessId);

    boolean existsByProductId(Long productId);

    boolean existsByBusinessIdAndProductId(Long businessId, Long productId);

    @Query("select i from Inventory i join fetch i.product where i.id = :id and i.businessId = :businessId")
    Optional<Inventory> findDetailed(Long id, Long businessId);

    @Query(value = "select i from Inventory i join fetch i.product where i.businessId = :businessId",
            countQuery = "select count(i) from Inventory i where i.businessId = :businessId")
    Page<Inventory> findPageByBusinessId(Long businessId, Pageable pageable);

    /** Items at or below their minimum threshold (including out of stock), most critical first. */
    @Query("""
            select i from Inventory i join fetch i.product
            where i.businessId = :businessId and i.currentQuantity <= i.minimumStockThreshold
            order by i.currentQuantity, i.product.name
            """)
    List<Inventory> findAtOrBelowThreshold(Long businessId);

    @Query("select i from Inventory i join fetch i.product where i.businessId = :businessId order by i.product.name")
    List<Inventory> findAllDetailedByBusinessId(Long businessId);

    /**
     * Locks the given inventory rows ({@code SELECT ... FOR UPDATE}) in ascending id order. A
     * consistent lock order prevents deadlocks between concurrent multi-item sales.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "10000"))
    @Query("select i from Inventory i where i.businessId = :businessId and i.id in :ids order by i.id")
    List<Inventory> lockAllForUpdate(Long businessId, Collection<Long> ids);

    @Query("""
            select i from Inventory i join fetch i.product
            where i.businessId = :businessId and i.currentQuantity <= 0
            order by i.product.name
            """)
    List<Inventory> findOutOfStock(Long businessId);

    @Query("""
            select count(i) from Inventory i where i.businessId = :businessId
            and i.currentQuantity > 0 and i.currentQuantity <= i.minimumStockThreshold
            """)
    long countLow(Long businessId);

    @Query("select count(i) from Inventory i where i.businessId = :businessId and i.currentQuantity <= 0")
    long countOut(Long businessId);

    long countByBusinessId(Long businessId);
}

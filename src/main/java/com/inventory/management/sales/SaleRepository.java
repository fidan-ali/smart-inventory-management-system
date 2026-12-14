package com.inventory.management.sales;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    boolean existsByBusinessId(Long businessId);

    @EntityGraph(attributePaths = {"items"})
    Optional<Sale> findWithItemsByIdAndBusinessId(Long id, Long businessId);

    @Query("""
            select s from Sale s
            where s.businessId = :businessId and s.createdAt >= :from and s.createdAt < :toExclusive
            """)
    Page<Sale> findPage(Long businessId, Instant from, Instant toExclusive, Pageable pageable);
}

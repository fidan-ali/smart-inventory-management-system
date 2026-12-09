package com.inventory.management.supplier;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    Optional<Supplier> findByIdAndBusinessId(Long id, Long businessId);

    Page<Supplier> findByBusinessId(Long businessId, Pageable pageable);

    boolean existsByBusinessIdAndNameIgnoreCase(Long businessId, String name);

    boolean existsByBusinessIdAndNameIgnoreCaseAndIdNot(Long businessId, String name, Long id);

    @Query("select s from Supplier s join s.products p where p.id = :productId and s.businessId = :businessId order by s.name")
    List<Supplier> findByProductId(Long businessId, Long productId);
}

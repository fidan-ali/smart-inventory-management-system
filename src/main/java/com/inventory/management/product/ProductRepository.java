package com.inventory.management.product;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Locale;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndBusinessId(Long id, Long businessId);

    boolean existsByBusinessIdAndNameIgnoreCase(Long businessId, String name);

    boolean existsByBusinessIdAndNameIgnoreCaseAndIdNot(Long businessId, String name, Long id);

    static Specification<Product> ofBusiness(Long businessId) {
        return (root, query, cb) -> cb.equal(root.get("businessId"), businessId);
    }

    static Specification<Product> nameContains(String search) {
        return (root, query, cb) -> search == null || search.isBlank() ? null
                : cb.like(cb.lower(root.get("name")), "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
    }

    static Specification<Product> inCategory(String category) {
        return (root, query, cb) -> category == null || category.isBlank() ? null
                : cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase(Locale.ROOT));
    }
}

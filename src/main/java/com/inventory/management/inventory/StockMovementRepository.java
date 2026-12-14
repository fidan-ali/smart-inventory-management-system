package com.inventory.management.inventory;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long>,
        JpaSpecificationExecutor<StockMovement> {

    List<StockMovement> findAllByReferenceIdAndMovementType(Long referenceId, MovementType movementType);

    long countByBusinessIdAndMovementTypeNot(Long businessId, MovementType movementType);

    static Specification<StockMovement> ofBusiness(Long businessId) {
        return (root, query, cb) -> cb.equal(root.get("businessId"), businessId);
    }

    static Specification<StockMovement> ofInventory(Long inventoryId) {
        return (root, query, cb) -> inventoryId == null ? null : cb.equal(root.get("inventory").get("id"), inventoryId);
    }

    static Specification<StockMovement> ofType(MovementType type) {
        return (root, query, cb) -> type == null ? null : cb.equal(root.get("movementType"), type);
    }

    static Specification<StockMovement> createdBetween(Instant from, Instant toExclusive) {
        return (root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("createdAt"), from),
                cb.lessThan(root.get("createdAt"), toExclusive));
    }
}

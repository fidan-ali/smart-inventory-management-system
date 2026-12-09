package com.inventory.management.inventory;

import com.inventory.management.common.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Acquires pessimistic row locks on inventory items and guarantees that the returned entities
 * reflect the latest committed state. Without the refresh, an entity already loaded into the
 * persistence context before the lock was taken would keep its stale quantity and cause a lost
 * update.
 */
@Component
public class InventoryLocker {

    private final InventoryRepository inventoryRepository;
    private final EntityManager entityManager;

    public InventoryLocker(InventoryRepository inventoryRepository, EntityManager entityManager) {
        this.inventoryRepository = inventoryRepository;
        this.entityManager = entityManager;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, Inventory> lock(Long businessId, Collection<Long> inventoryIds) {
        TreeSet<Long> ids = new TreeSet<>(inventoryIds);
        List<Inventory> locked = inventoryRepository.lockAllForUpdate(businessId, ids);
        Map<Long, Inventory> result = new LinkedHashMap<>();
        for (Inventory inventory : locked) {
            entityManager.refresh(inventory);
            result.put(inventory.getId(), inventory);
        }
        for (Long id : ids) {
            if (!result.containsKey(id)) {
                throw ResourceNotFoundException.of("Inventory item", id);
            }
        }
        return result;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Inventory lock(Long businessId, Long inventoryId) {
        return lock(businessId, List.of(inventoryId)).get(inventoryId);
    }
}

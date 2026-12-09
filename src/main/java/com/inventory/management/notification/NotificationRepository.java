package com.inventory.management.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Optional<Notification> findByIdAndBusinessId(Long id, Long businessId);

    Page<Notification> findByBusinessId(Long businessId, Pageable pageable);

    Page<Notification> findByBusinessIdAndReadFalse(Long businessId, Pageable pageable);

    long countByBusinessIdAndReadFalse(Long businessId);

    List<Notification> findAllByInventoryIdOrderById(Long inventoryId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.read = true where n.businessId = :businessId and n.read = false")
    int markAllRead(Long businessId);
}

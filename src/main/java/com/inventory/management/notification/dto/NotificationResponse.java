package com.inventory.management.notification.dto;

import com.inventory.management.notification.NotificationType;

import java.time.Instant;

public record NotificationResponse(Long id, Long inventoryId, NotificationType type, String title, String message,
                                   boolean read, Instant createdAt) {
}

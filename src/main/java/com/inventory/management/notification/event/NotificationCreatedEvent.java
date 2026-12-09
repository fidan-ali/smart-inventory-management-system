package com.inventory.management.notification.event;

import com.inventory.management.notification.dto.NotificationResponse;

/**
 * In-process event raised when a notification is persisted. Real-time listeners (SSE) react only
 * after the transaction commits.
 */
public record NotificationCreatedEvent(Long businessId, NotificationResponse notification) {
}

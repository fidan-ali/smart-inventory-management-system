package com.inventory.management.notification;

import com.inventory.management.notification.dto.NotificationResponse;
import org.springframework.stereotype.Component;

@Component
public class NotificationMapper {

    public NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getInventoryId(), notification.getType(),
                notification.getTitle(), notification.getMessage(), notification.isRead(), notification.getCreatedAt());
    }
}

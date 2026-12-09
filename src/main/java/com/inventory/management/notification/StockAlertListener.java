package com.inventory.management.notification;

import com.inventory.management.business.Business;
import com.inventory.management.business.BusinessRepository;
import com.inventory.management.inventory.event.StockStatusChangedEvent;
import com.inventory.management.notification.event.NotificationCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns stock status transitions into persisted in-app notifications. Runs synchronously in the stock-changing
 * transaction: if the sale rolls back, so does the notification.
 */
@Component
public class StockAlertListener {

    private final NotificationRepository notificationRepository;
    private final BusinessRepository businessRepository;
    private final NotificationMessageFactory messageFactory;
    private final NotificationMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    public StockAlertListener(NotificationRepository notificationRepository, BusinessRepository businessRepository,
                              NotificationMessageFactory messageFactory, NotificationMapper mapper,
                              ApplicationEventPublisher eventPublisher) {
        this.notificationRepository = notificationRepository;
        this.businessRepository = businessRepository;
        this.messageFactory = messageFactory;
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onStockStatusChanged(StockStatusChangedEvent event) {
        StockAlertPolicy.notificationFor(event.previousStatus(), event.newStatus()).ifPresent(type -> {
            String businessName = businessRepository.findById(event.businessId()).map(Business::getName).orElse("-");
            Notification notification = notificationRepository.save(new Notification(event.businessId(),
                    event.inventoryId(), type, messageFactory.title(type),
                    messageFactory.message(type, businessName, event)));
            eventPublisher.publishEvent(new NotificationCreatedEvent(event.businessId(),
                    mapper.toResponse(notification)));
        });
    }
}

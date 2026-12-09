package com.inventory.management.notification;

import com.inventory.management.business.BusinessAccessService;
import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.notification.dto.NotificationResponse;
import com.inventory.management.notification.dto.UnreadCountResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final BusinessAccessService access;
    private final NotificationMapper mapper;
    private final NotificationStreamService streamService;

    public NotificationService(NotificationRepository repository, BusinessAccessService access,
                               NotificationMapper mapper, NotificationStreamService streamService) {
        this.repository = repository;
        this.access = access;
        this.mapper = mapper;
        this.streamService = streamService;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(Long businessId, Long userId, boolean unreadOnly, Pageable pageable) {
        access.requireMember(businessId, userId);
        var page = unreadOnly ? repository.findByBusinessIdAndReadFalse(businessId, pageable)
                : repository.findByBusinessId(businessId, pageable);
        return PageResponse.of(page, mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        return new UnreadCountResponse(repository.countByBusinessIdAndReadFalse(businessId));
    }

    @Transactional
    public NotificationResponse markRead(Long businessId, Long notificationId, Long userId) {
        access.requireMember(businessId, userId);
        Notification notification = repository.findByIdAndBusinessId(notificationId, businessId)
                .orElseThrow(() -> ResourceNotFoundException.of("Notification", notificationId));
        notification.setRead(true);
        return mapper.toResponse(notification);
    }

    @Transactional
    public int markAllRead(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        return repository.markAllRead(businessId);
    }

    @Transactional(readOnly = true)
    public SseEmitter subscribe(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        return streamService.subscribe(businessId);
    }
}

package com.inventory.management.notification;

import com.inventory.management.common.dto.PageResponse;
import com.inventory.management.notification.dto.NotificationResponse;
import com.inventory.management.notification.dto.UnreadCountResponse;
import com.inventory.management.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/notifications")
@Tag(name = "Notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PageResponse<NotificationResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                                   @PathVariable Long businessId,
                                                   @RequestParam(defaultValue = "false") boolean unreadOnly,
                                                   @ParameterObject @PageableDefault(size = 20, sort = "createdAt",
                                                           direction = Sort.Direction.DESC) Pageable pageable) {
        return notificationService.list(businessId, user.id(), unreadOnly, pageable);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal AuthenticatedUser user,
                                           @PathVariable Long businessId) {
        return notificationService.unreadCount(businessId, user.id());
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a notification as read")
    public NotificationResponse markRead(@AuthenticationPrincipal AuthenticatedUser user,
                                         @PathVariable Long businessId, @PathVariable Long notificationId) {
        return notificationService.markRead(businessId, notificationId, user.id());
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark all notifications of the business as read")
    public Map<String, Integer> markAllRead(@AuthenticationPrincipal AuthenticatedUser user,
                                            @PathVariable Long businessId) {
        return Map.of("updated", notificationService.markAllRead(businessId, user.id()));
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Real-time notification stream (Server-Sent Events)",
            description = "Requires the Authorization header; use an SSE client that supports custom headers.")
    public SseEmitter stream(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId) {
        return notificationService.subscribe(businessId, user.id());
    }
}

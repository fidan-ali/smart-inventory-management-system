package com.inventory.management.notification;

import com.inventory.management.notification.event.NotificationCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Pushes new notifications to connected dashboards over Server-Sent Events. SSE is used instead
 * of WebSocket because traffic is strictly server-to-client and SSE works over plain HTTP with
 * the existing JWT security. Subscriptions are held in memory, so with several instances each
 * client only receives notifications produced by the instance it is connected to (documented
 * limitation; persisted notifications remain the source of truth).
 */
@Service
public class NotificationStreamService {

    private static final Logger log = LoggerFactory.getLogger(NotificationStreamService.class);
    private static final long TIMEOUT_MILLIS = Duration.ofMinutes(30).toMillis();

    private final Map<Long, Set<SseEmitter>> emittersByBusiness = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long businessId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        Set<SseEmitter> emitters = emittersByBusiness.computeIfAbsent(businessId, id -> new CopyOnWriteArraySet<>());
        emitters.add(emitter);
        Runnable remove = () -> emitters.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        try {
            emitter.send(SseEmitter.event().name("connected").data("subscribed"));
        } catch (IOException e) {
            remove.run();
        }
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        Set<SseEmitter> emitters = emittersByBusiness.getOrDefault(event.businessId(), Set.of());
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("notification").id(String.valueOf(event.notification().id()))
                        .data(event.notification()));
            } catch (IOException | IllegalStateException e) {
                log.debug("Dropping closed SSE subscriber: {}", e.getMessage());
                emitters.remove(emitter);
            }
        }
    }

    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        emittersByBusiness.values().forEach(emitters -> emitters.forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(emitter);
            }
        }));
    }

    int subscriberCount(Long businessId) {
        return emittersByBusiness.getOrDefault(businessId, Set.of()).size();
    }
}

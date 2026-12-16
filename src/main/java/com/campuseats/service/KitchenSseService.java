package com.campuseats.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
@Slf4j
public class KitchenSseService {

    private static final long TIMEOUT_MS = 30L * 60L * 1000L;

    private final Map<Long, CopyOnWriteArrayList<SseEmitter>> sellerEmitters = new ConcurrentHashMap<>();
    private final Map<Long, CopyOnWriteArrayList<SseEmitter>> orderEmitters = new ConcurrentHashMap<>();

    public SseEmitter subscribeSeller(Long sellerId) {
        return register(sellerEmitters, sellerId);
    }

    public SseEmitter subscribeOrder(Long orderId) {
        return register(orderEmitters, orderId);
    }

    public void notifySellerNewOrder(Long sellerId, Long orderId) {
        sendEvent(sellerEmitters.get(sellerId), "new-order", "order-" + orderId);
    }

    public void notifyStatusChanged(Long sellerId, Long orderId, String newStatus) {
        sendEvent(sellerEmitters.get(sellerId), "status-changed", newStatus);
        sendEvent(orderEmitters.get(orderId), "status-changed", newStatus);
    }

    private SseEmitter register(Map<Long, CopyOnWriteArrayList<SseEmitter>> registry, Long key) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        CopyOnWriteArrayList<SseEmitter> list = registry.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        Runnable cleanup = () -> list.remove(emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException e) {
            cleanup.run();
        }
        return emitter;
    }

    private void sendEvent(List<SseEmitter> emitters, String eventName, String data) {
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (IOException ex) {
                emitters.remove(emitter);
                log.debug("Removed stale SSE emitter for event {}", eventName);
            }
        }
    }
}

package com.dev.backend.service.impl;

import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.service.KotRealtimeService;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class KotRealtimeServiceImpl implements KotRealtimeService {

    private static final long TIMEOUT_MS = 30L * 60L * 1000L;

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    @Override
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        send(emitter, "connected", "Kitchen stream connected");
        return emitter;
    }

    @Override
    public void publishOrderCreated(DonMonResponse order) {
        broadcast("kot-created", order);
    }

    @Override
    public void publishOrderUpdated(DonMonResponse order) {
        broadcast("kot-updated", order);
    }

    private void broadcast(String eventName, DonMonResponse order) {
        for (SseEmitter emitter : emitters) {
            send(emitter, eventName, order);
        }
    }

    private void send(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
        } catch (IOException | IllegalStateException ex) {
            emitter.completeWithError(ex);
            emitters.remove(emitter);
        }
    }
}

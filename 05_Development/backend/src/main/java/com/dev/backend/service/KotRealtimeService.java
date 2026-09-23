package com.dev.backend.service;

import com.dev.backend.dto.response.DonMonResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface KotRealtimeService {
    SseEmitter subscribe();

    void publishOrderCreated(DonMonResponse order);

    void publishOrderUpdated(DonMonResponse order);
}

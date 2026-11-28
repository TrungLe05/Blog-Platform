package com.example.blogai.realtime;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** {@code codequill_ws_sessions}: open STOMP sessions (docs/admin-roadmap.md §4.2). */
@Component
public class WebSocketSessionMetrics {

    private final Set<String> sessions = ConcurrentHashMap.newKeySet();

    public WebSocketSessionMetrics(MeterRegistry registry) {
        Gauge.builder("codequill.ws.sessions", sessions, Set::size)
                .description("Open STOMP sessions")
                .register(registry);
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        String id = (String) event.getMessage().getHeaders().get("simpSessionId");
        if (id != null) sessions.add(id);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        sessions.remove(event.getSessionId());
    }
}

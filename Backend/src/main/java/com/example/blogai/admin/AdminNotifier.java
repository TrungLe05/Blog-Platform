package com.example.blogai.admin;

import com.example.blogai.realtime.NotificationPayload;
import com.example.blogai.realtime.WebSocketService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;

/**
 * Tells a user about an admin or moderation decision on /queue/notifications, once the
 * transaction has committed (types ACCOUNT_WARNED, ACCOUNT_SUSPENDED, BLOG_HIDDEN, BLOG_RESTORED).
 */
@Component
@RequiredArgsConstructor
public class AdminNotifier {

    private final WebSocketService webSocketService;

    public void notifyAfterCommit(UUID userId, String type, String message, String blogId) {
        NotificationPayload payload = NotificationPayload.builder()
                .type(type)
                .fromUserName("Codequill")
                .data(blogId == null ? message : java.util.Map.of("message", message == null ? "" : message, "blogId", blogId))
                .timestamp(Instant.now())
                .build();
        Runnable send = () -> webSocketService.sendToUser(userId, "/queue/notifications", payload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { send.run(); }
            });
        } else {
            send.run();
        }
    }
}

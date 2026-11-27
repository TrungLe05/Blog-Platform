package com.example.blogai.chat;

import com.example.blogai.chat.entity.Conversation;
import com.example.blogai.common.exception.AppException;

import com.example.blogai.chat.dto.ChatMessagePayload;
import com.example.blogai.chat.dto.TypingPayload;
import com.example.blogai.realtime.WebSocketService;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import java.util.UUID;

@Slf4j
@Controller
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class TypingController {
    WebSocketService webSocketService;
    MessageService messageService;
    @MessageMapping("/typing")
    public void handleTyping(
            @Payload TypingPayload payload,
            @AuthenticationPrincipal UsernamePasswordAuthenticationToken auth) {
        if (auth == null || payload.getConversationId() == null) return;
        User sender = (User) auth.getPrincipal();

        // Only participants may signal typing, and only to the other participant of that
        // conversation; the client-supplied receiverId is ignored.
        Conversation conv;
        try {
            conv = messageService.requireParticipant(UUID.fromString(payload.getConversationId()), sender.getId());
        } catch (AppException | IllegalArgumentException e) {
            return;
        }
        UUID receiverId = conv.getParticipantA().getId().equals(sender.getId())
                ? conv.getParticipantB().getId()
                : conv.getParticipantA().getId();

        webSocketService.sendToUser(
                receiverId,
                "/queue/messages",
                ChatMessagePayload.builder()
                        .type(payload.isTyping() ? "TYPING" : "STOP_TYPING")
                        .conversationId(payload.getConversationId())
                        .senderId(sender.getId().toString())
                        .senderName(sender.getFullName())
                        .build()
        );
    }
}

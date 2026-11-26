package com.example.blogai.chat;

import com.example.blogai.chat.dto.ChatMessagePayload;
import com.example.blogai.chat.dto.MessageResponse;
import com.example.blogai.chat.dto.SendMessageRequest;
import com.example.blogai.chat.entity.Conversation;
import com.example.blogai.chat.entity.Message;
import com.example.blogai.chat.entity.MessageType;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.follow.FollowRepository;
import com.example.blogai.realtime.NotificationPayload;
import com.example.blogai.realtime.WebSocketService;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Service
@RequiredArgsConstructor
public class MessageService {

    MessageRepository messageRepository;
    UserRepository userRepository;
    ConversationRepository conversationRepository;
    WebSocketService webSocketService;
    MessageMapper messageMapper;
    FollowRepository followRepository;

    @NonFinal
    @Value("${cloudinary.cloud-name}")
    String cloudName;

    static final int MAX_PAGE_SIZE = 100;

    /** The conversation, if the user is one of its two participants; otherwise FORBIDDEN. */
    public Conversation requireParticipant(UUID conversationId, UUID userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND));
        if (!isParticipant(conv, userId)) throw new AppException(ErrorCode.FORBIDDEN);
        return conv;
    }

    private static boolean isParticipant(Conversation conv, UUID userId) {
        return conv.getParticipantA().getId().equals(userId)
                || conv.getParticipantB().getId().equals(userId);
    }

    private static UUID otherParticipant(Conversation conv, UUID userId) {
        return conv.getParticipantA().getId().equals(userId)
                ? conv.getParticipantB().getId()
                : conv.getParticipantA().getId();
    }

    @Transactional
    public MessageResponse sendMessage(UUID senderId, UUID conversationId, SendMessageRequest request) {
        Conversation conv = requireParticipant(conversationId, senderId);
        UUID receiverId = otherParticipant(conv, senderId);

        // Chat is only allowed while both users still follow each other (audit M-5)
        if (!followRepository.existsByFollowerIdAndFollowingId(senderId, receiverId)
                || !followRepository.existsByFollowerIdAndFollowingId(receiverId, senderId)) {
            throw new AppException(ErrorCode.CHAT_NOT_ALLOWED);
        }

        MessageType type = parseType(request.getType());
        // Attachments must point at files uploaded through /messages/upload/chat (audit M-6)
        if (type != MessageType.TEXT && (request.getFileUrl() == null
                || !request.getFileUrl().startsWith(cloudinaryPrefix()))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        Message msg = messageMapper.toEntity(request);
        msg.setConversation(conv);
        msg.setSender(sender);
        msg.setContent(request.getContent() != null ? request.getContent() : "");
        msg.setType(type);
        messageRepository.save(msg);

        // Push realtime tới receiver
        ChatMessagePayload payload = ChatMessagePayload.builder()
                .type("NEW_MESSAGE")
                .conversationId(conv.getId().toString())
                .messageId(msg.getId().toString())
                .senderId(senderId.toString())
                .senderName(sender.getFullName())
                .senderAvatar(sender.getAvatarUrl())
                .content(request.getContent())
                .messageType(msg.getType().name())
                .fileUrl(request.getFileUrl())
                .fileName(request.getFileName())
                .fileSize(request.getFileSize())
                .createdAt(msg.getCreatedAt() != null
                        ? msg.getCreatedAt().toString()
                        : Instant.now().toString())
                .build();

        webSocketService.sendToUser(receiverId, "/queue/messages", payload);

        webSocketService.sendToUser(receiverId, "/queue/notifications",
                NotificationPayload.builder()
                        .type("NEW_MESSAGE")
                        .fromUserId(senderId.toString())
                        .fromUserName(sender.getFullName())
                        .fromAvatarUrl(sender.getAvatarUrl())
                        .conversationId(conv.getId().toString())
                        .timestamp(Instant.now())
                        .build()
        );
        return messageMapper.toResponse(msg);
    }

    @Transactional
    public void markAsRead(UUID conversationId, UUID userId) {
        // check membership first: anyone could mark any conversation as read before (audit M-4)
        Conversation conv = requireParticipant(conversationId, userId);
        messageRepository.markAllAsRead(conversationId, userId);
        UUID otherUserId = otherParticipant(conv, userId);

        webSocketService.sendToUser(otherUserId, "/queue/messages",
                ChatMessagePayload.builder()
                        .type("READ")
                        .conversationId(conversationId.toString())
                        .build()
        );
    }

    @Transactional(readOnly = true)
    // MessageService.java
    public List<MessageResponse> getMessages(UUID conversationId, UUID userId, int limit, String before) {
        requireParticipant(conversationId, userId);
        limit = Math.max(1, Math.min(limit, MAX_PAGE_SIZE));

        List<Message> messages;

        if (before == null) {
            // Lần đầu load — lấy 20 tin nhắn mới nhất
            messages = messageRepository
                    .findTopByConversationIdOrderByCreatedAtDesc(conversationId, PageRequest.of(0, limit));
        } else {
            // Load thêm — lấy 20 tin nhắn trước cursor
            Instant cursor;
            try {
                cursor = Instant.parse(before);
            } catch (DateTimeParseException e) {
                throw new AppException(ErrorCode.INVALID_REQUEST);
            }
            messages = messageRepository
                    .findByConversationIdAndCreatedAtBeforeOrderByCreatedAtDesc(
                            conversationId, cursor, PageRequest.of(0, limit));
        }

        // Reverse lại để hiển thị đúng thứ tự cũ → mới
        Collections.reverse(messages);
        return messages.stream().map(messageMapper::toResponse).toList();
    }

    private MessageResponse toResponse(Message m, User sender) {
        return MessageResponse.builder()
                .id(m.getId().toString())
                .conversationId(m.getConversation().getId().toString())
                .senderId(sender.getId().toString())
                .senderName(sender.getFullName())
                .senderAvatar(sender.getAvatarUrl())
                .content(m.getContent())
                .type(m.getType().name())
                .isRead(m.isRead())
                .createdAt(m.getCreatedAt())
                .build();
    }

    private static MessageType parseType(String type) {
        if (type == null || type.isBlank()) return MessageType.TEXT;
        try {
            return MessageType.valueOf(type);
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
    }

    /** Files we host: https://res.cloudinary.com/{our cloud}/ */
    public String cloudinaryPrefix() {
        return "https://res.cloudinary.com/" + cloudName + "/";
    }
}

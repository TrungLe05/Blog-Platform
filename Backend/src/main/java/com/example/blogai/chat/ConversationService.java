package com.example.blogai.chat;

import com.example.blogai.chat.dto.ConversationResponse;
import com.example.blogai.chat.entity.Conversation;
import com.example.blogai.chat.entity.ConversationParticipant;
import com.example.blogai.chat.entity.ConversationParticipantId;
import com.example.blogai.chat.entity.Message;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.follow.FollowRepository;
import com.example.blogai.user.UserMapper;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.List;
import java.util.UUID;

@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class ConversationService {

    ConversationRepository conversationRepository;
    ConversationParticipantRepository conversationParticipantRepository;
    MessageRepository messageRepository;
    FollowRepository followRepository;
    UserMapper userMapper;
    UserRepository userRepository;
    PlatformTransactionManager transactionManager;

    public ConversationResponse openConversation(UUID currentUserId, UUID targetUserId) {
        boolean aFollowB = followRepository.existsByFollowerIdAndFollowingId(currentUserId, targetUserId);
        boolean bFollowA = followRepository.existsByFollowerIdAndFollowingId(targetUserId, currentUserId);

        if (!aFollowB || !bFollowA) {
            throw new AppException(ErrorCode.CHAT_NOT_ALLOWED);
        }

        return toResponse(createIfNotExists(currentUserId, targetUserId), currentUserId);
    }

    /**
     * Find or create the conversation of two users. The follow-back hook (async) and a client
     * calling /conversations/open can race here; the loser hits the unique index on the pair,
     * so the insert runs in its own transaction and a conflict means "use the one just created".
     */
    public Conversation createIfNotExists(UUID userA, UUID userB) {
        return conversationRepository.findByParticipants(userA, userB).orElseGet(() -> {
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            try {
                return tx.execute(status -> createConversation(userA, userB));
            } catch (DataIntegrityViolationException e) {
                return conversationRepository.findByParticipants(userA, userB).orElseThrow(() -> e);
            }
        });
    }
    private Conversation createConversation(UUID userA, UUID userB) {
        User a = userRepository.findById(userA).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        User b = userRepository.findById(userB).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        Conversation conv = new Conversation();
        conv.setParticipantA(a);
        conv.setParticipantB(b);
        conv = conversationRepository.save(conv);

        // Tạo participants
        saveParticipant(conv, a);
        saveParticipant(conv, b);

        return conv;
    }

    private void saveParticipant(Conversation conv, User user) {
        ConversationParticipantId pid = new ConversationParticipantId();
        pid.setConversationId(conv.getId());
        pid.setUserId(user.getId());

        ConversationParticipant p = new ConversationParticipant();
        p.setId(pid);
        p.setConversation(conv);
        p.setUser(user);
        conversationParticipantRepository.save(p);
    }

    public List<ConversationResponse> getConversations(UUID userId) {
        return conversationRepository.findByParticipantId(userId)
                .stream()
                .map(conv -> toResponse(conv,userId))
                .toList();
    }

    private ConversationResponse toResponse(Conversation conv, UUID currentUserId) {
        User other = conv.getParticipantA().getId().equals(currentUserId)
                ? conv.getParticipantB()
                : conv.getParticipantA();

        Message lastMsg = messageRepository.findLastMessage(conv.getId()).orElse(null);
        int unreadCount = messageRepository.countUnread(conv.getId(), currentUserId);

        return ConversationResponse.builder()
                .id(conv.getId().toString())
                .otherUser(userMapper.toPublicResponse(other))
                .createdAt(conv.getCreatedAt())
                .lastMessage(lastMsg != null ? lastMsg.getContent() : null)
                .lastMessageAt(lastMsg != null ? lastMsg.getCreatedAt() : null)
                .lastMessageSenderId(lastMsg != null ? lastMsg.getSender().getId().toString() : null)
                .unreadCount(unreadCount)
                .build();
    }
}

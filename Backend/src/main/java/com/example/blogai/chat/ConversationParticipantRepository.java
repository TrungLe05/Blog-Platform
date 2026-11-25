package com.example.blogai.chat;

import com.example.blogai.chat.entity.ConversationParticipant;
import com.example.blogai.chat.entity.ConversationParticipantId;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ConversationParticipantRepository extends JpaRepository<ConversationParticipant, ConversationParticipantId> {

}

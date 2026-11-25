package com.example.blogai.chat.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TypingPayload {
     String conversationId;
     String receiverId;
     boolean typing;
}

package com.example.blogai.ai.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AiPromptHistoryResponse {
    String id;
    String content;
    String updatedBy;
    Instant createdAt;
}

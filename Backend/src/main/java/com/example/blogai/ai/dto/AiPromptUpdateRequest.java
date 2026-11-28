package com.example.blogai.ai.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

/** Save guidance; {@code version} is what the admin loaded (null when editing the default). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AiPromptUpdateRequest {
    String content;
    Integer version;
}

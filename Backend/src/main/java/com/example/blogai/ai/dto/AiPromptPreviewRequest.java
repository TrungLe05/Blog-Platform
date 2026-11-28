package com.example.blogai.ai.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * "Try it" in the admin prompt editor (§2.5): runs the feature with {@code content} as guidance
 * (unsaved) on {@code sampleText}. Review and moderation also read {@code title} and {@code summary}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AiPromptPreviewRequest {
    String content;
    String sampleText;
    String title;
    String summary;
    /** Rewrite prompts only: title, summary or content (length limit). */
    String fieldType;
}

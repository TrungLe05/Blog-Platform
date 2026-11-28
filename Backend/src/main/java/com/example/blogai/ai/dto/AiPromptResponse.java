package com.example.blogai.ai.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** One editable prompt for the admin area (docs/admin-roadmap.md §2.5). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AiPromptResponse {
    String key;
    String description;
    /** Guidance in force (the admin's text or the default). */
    String content;
    String defaultContent;
    boolean customized;
    /** Send back on save; null while the default is in force. */
    Integer version;
    String updatedBy;
    Instant updatedAt;
    /** What the code appends after the guidance; read only. */
    String contract;
}

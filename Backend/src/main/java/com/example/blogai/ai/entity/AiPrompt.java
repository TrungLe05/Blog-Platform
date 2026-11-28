package com.example.blogai.ai.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/** An admin's override of one prompt's guidance (docs/admin-roadmap.md §2.3). No row = the default from code. */
@Entity
@Table(name = "ai_prompts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPrompt {

    @Id
    @Column(name = "prompt_key", length = 48)
    private String key;

    @Column(name = "content", nullable = false, length = Integer.MAX_VALUE)
    private String content;

    /** Optimistic lock: two admins saving the same prompt cannot overwrite each other silently. */
    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

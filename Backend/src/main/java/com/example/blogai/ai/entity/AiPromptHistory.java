package com.example.blogai.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Every saved (or reset) text of a prompt, so an admin can restore an earlier one (§2.3). */
@Entity
@Table(name = "ai_prompt_history")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPromptHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "prompt_key", nullable = false, length = 48)
    private String key;

    @Column(name = "content", nullable = false, length = Integer.MAX_VALUE)
    private String content;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

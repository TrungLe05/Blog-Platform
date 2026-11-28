package com.example.blogai.moderation.entity;

import com.example.blogai.blog.entity.Blog;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * One reason to look at a story (docs/admin-roadmap.md §3.5): an AI verdict, a reader's report,
 * or the author's appeal against hiding. OPEN ones form the admin queue.
 */
@Entity
@Table(name = "moderation_reports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationReport {

    public enum Source { AI, USER_REPORT, APPEAL }
    public enum Status { OPEN, RESOLVED }
    /** KEEP = fine, stays up; HIDE = hidden; RESTORE = was hidden, shown again. */
    public enum Resolution { KEEP, HIDE, RESTORE }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blog_id", nullable = false)
    private Blog blog;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 16)
    private Source source;

    /** AI only: OK, REVIEW or BLOCK. */
    @Column(name = "verdict", length = 16)
    private String verdict;

    /** Comma-separated categories (AI) or the reader's chosen reason. */
    @Column(name = "categories", length = Integer.MAX_VALUE)
    private String categories;

    @Column(name = "confidence")
    private Double confidence;

    @Column(name = "evidence", length = Integer.MAX_VALUE)
    private String evidence;

    /** The model's reason, the reader's note, or the author's appeal text. */
    @Column(name = "reason", length = Integer.MAX_VALUE)
    private String reason;

    @Column(name = "model", length = 64)
    private String model;

    @Column(name = "prompt_version")
    private Integer promptVersion;

    @Column(name = "content_hash", length = 64)
    private String contentHash;

    @Column(name = "reporter_id")
    private UUID reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private Status status;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 16)
    private Resolution resolution;

    @Column(name = "resolution_note", length = Integer.MAX_VALUE)
    private String resolutionNote;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

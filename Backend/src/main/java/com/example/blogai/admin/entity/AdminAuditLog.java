package com.example.blogai.admin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** One admin action (docs/admin-roadmap.md §1.3). Insert only. */
@Entity
@Table(name = "admin_audit_log")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "admin_id")
    private UUID adminId;

    @Column(name = "action", nullable = false, length = 48)
    private String action;

    @Column(name = "target_type", length = 24)
    private String targetType;

    @Column(name = "target_id", length = 64)
    private String targetId;

    /** JSON text: what changed (before/after, reason). */
    @Column(name = "details", length = Integer.MAX_VALUE)
    private String details;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

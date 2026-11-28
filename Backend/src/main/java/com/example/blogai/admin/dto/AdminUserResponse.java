package com.example.blogai.admin.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** A user as the admin area sees it, email included (docs/admin-roadmap.md §1.4). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminUserResponse {
    String id;
    String email;
    String fullName;
    String avatarUrl;
    String role;
    String provider;
    String status;
    String statusReason;
    Instant suspendedUntil;
    boolean emailVerified;
    boolean twoFactorEnabled;
    Instant createdAt;
    long publishedCount;
    long hiddenCount;
}

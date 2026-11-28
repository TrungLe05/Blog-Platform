package com.example.blogai.user.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
public class UserResponse {
    String id;
    String email;
    String fullName;
    String avatarUrl;
    String role;
    boolean isFollowing;
    /** Own account only (/auth/me): ACTIVE, WARNED or SUSPENDED, with the admin's reason (admin-roadmap §1.1). */
    String status;
    String statusReason;
    Instant suspendedUntil;
}

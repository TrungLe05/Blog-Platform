package com.example.blogai.user.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * What other people may see about a user: author cards, search results, follower lists,
 * chat participants. No email or role (audit 28/11 S-1); only /auth/me returns those.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
public class PublicUserResponse {
    String id;
    String fullName;
    String avatarUrl;
    boolean isFollowing;
}

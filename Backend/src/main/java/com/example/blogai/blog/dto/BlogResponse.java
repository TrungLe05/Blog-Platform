package com.example.blogai.blog.dto;

import com.example.blogai.user.dto.PublicUserResponse;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BlogResponse {
    String blogId;
    String title;
    String content;
    String summary;
    String coverImageUrl;
    PublicUserResponse author;
    String blogStatus;
    Integer viewCount;
    List<String> tags;
    String createdAt;
    /** ISO-8601, for structured data and the sitemap (createdAt above is dd/MM/yyyy for display). */
    Instant publishedAt;
    Instant updatedAt;
    long likeCount;
    boolean likedByCurrentUser;
    /** Author-only: NONE, PENDING, FLAGGED, HIDDEN or CLEARED (admin-roadmap §3.5); null for readers. */
    String moderationState;
}

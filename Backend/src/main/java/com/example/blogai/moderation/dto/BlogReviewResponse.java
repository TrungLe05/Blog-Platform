package com.example.blogai.moderation.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.List;

/** A story as the admin reviews it: full content (hidden ones too), author, every report. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BlogReviewResponse {
    String blogId;
    String title;
    String summary;
    String content;
    String coverImageUrl;
    String status;
    String moderationState;
    Instant updatedAt;
    String authorId;
    String authorName;
    String authorEmail;
    String authorStatus;
    List<ReportResponse> reports;
}

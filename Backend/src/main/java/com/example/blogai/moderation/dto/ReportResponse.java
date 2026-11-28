package com.example.blogai.moderation.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.List;

/** One entry of the admin moderation queue (docs/admin-roadmap.md §4.1). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ReportResponse {
    String id;
    String blogId;
    String blogTitle;
    String blogModerationState;
    String authorId;
    String authorName;
    String source;
    String verdict;
    List<String> categories;
    Double confidence;
    String evidence;
    String reason;
    String model;
    Integer promptVersion;
    String reporterId;
    String status;
    String resolution;
    String resolutionNote;
    Instant resolvedAt;
    Instant createdAt;
}

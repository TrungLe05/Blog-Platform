package com.example.blogai.admin.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

/** The admin overview (docs/admin-roadmap.md §4.1). AI figures count since the last restart. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminStatsResponse {
    long usersTotal;
    long usersNew7d;
    long usersWarned;
    long usersSuspended;
    long blogsPublished;
    long blogsPublished7d;
    long blogsFlagged;
    long blogsHidden;
    long blogsPending;
    long reportsOpen;
    long userReports7d;
    long aiRequests;
    long aiErrors;
    double aiMeanSeconds;
    /** One point per day for the last 14 days, oldest first. */
    List<DayCount> signups;
    List<DayCount> publications;
    /** Grafana for system metrics; empty when not configured. */
    String grafanaUrl;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DayCount {
        String day;
        long count;
    }
}

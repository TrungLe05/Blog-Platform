package com.example.blogai.blog.entity;

/**
 * Where a story stands in moderation (docs/admin-roadmap.md §3.5); separate from {@link BlogStatus}.
 * Stored as text (blogs.moderation_state). Public lists leave out {@link #HIDDEN}.
 */
public enum ModerationState {
    /** Never checked, or checked and fine. */
    NONE,
    /** Waiting for the model (or its call failed and will be retried). */
    PENDING,
    /** Visible, but in the admin queue. */
    FLAGGED,
    /** Only the author (and admins) can see it. */
    HIDDEN,
    /** An admin reviewed it and kept it up. */
    CLEARED
}

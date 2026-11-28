package com.example.blogai.user.entity;

/** docs/admin-roadmap.md §1.1. Stored as text (users.status). */
public enum AccountStatus {
    ACTIVE,
    /** Nothing is blocked; the user sees the admin's reason. */
    WARNED,
    /** No login, refresh, REST or STOMP until {@code suspended_until} (or until lifted). */
    SUSPENDED
}

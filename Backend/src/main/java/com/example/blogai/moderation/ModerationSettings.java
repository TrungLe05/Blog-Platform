package com.example.blogai.moderation;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * {@code app.moderation.*} (docs/admin-roadmap.md §3.4). Auto-hide starts off (decision D-5):
 * the model only flags stories for admins until its false-positive rate has been measured.
 */
@Getter
@Component
public class ModerationSettings {

    /** Send published stories to the model at all. */
    @Value("${app.moderation.enabled:true}")
    private boolean enabled;

    /** BLOCK with confidence >= hideThreshold hides the story (otherwise it is only flagged). */
    @Value("${app.moderation.auto-hide:false}")
    private boolean autoHide;

    @Value("${app.moderation.hide-threshold:0.85}")
    private double hideThreshold;

    /** This many open reader reports put a story in the admin queue (state FLAGGED). */
    @Value("${app.moderation.reports-to-flag:3}")
    private int reportsToFlag;
}

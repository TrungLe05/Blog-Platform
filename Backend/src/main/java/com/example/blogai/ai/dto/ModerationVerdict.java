package com.example.blogai.ai.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The moderation model's answer (docs/admin-roadmap.md §3.1). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ModerationVerdict {

    public static final Set<String> VERDICTS = Set.of("OK", "REVIEW", "BLOCK");
    public static final Set<String> CATEGORIES =
            Set.of("HATE", "HARASSMENT", "SEXUAL", "VIOLENCE", "SELF_HARM", "ILLEGAL", "SPAM", "PERSONAL_DATA");

    String verdict;
    List<String> categories;
    Double confidence;
    String evidence;
    String reason;

    /** Upper-cases values, drops unknown categories, clamps confidence; an unknown verdict becomes REVIEW. */
    public ModerationVerdict normalized() {
        String v = verdict == null ? "REVIEW" : verdict.trim().toUpperCase(Locale.ROOT);
        List<String> cats = categories == null ? List.of() : categories.stream()
                .filter(c -> c != null)
                .map(c -> c.trim().toUpperCase(Locale.ROOT))
                .filter(CATEGORIES::contains)
                .distinct()
                .toList();
        double c = confidence == null ? 0.5 : Math.max(0, Math.min(1, confidence));
        return ModerationVerdict.builder()
                .verdict(VERDICTS.contains(v) ? v : "REVIEW")
                .categories(cats)
                .confidence(c)
                .evidence(cut(evidence, 500))
                .reason(cut(reason, 500))
                .build();
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        String t = s.strip();
        return t.length() > max ? t.substring(0, max) : t;
    }
}

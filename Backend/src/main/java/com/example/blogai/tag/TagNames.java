package com.example.blogai.tag;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One spelling per tag: "Spring Boot", "spring_boot" and " SPRING-boot " are all stored as "spring-boot".
 * Lowercase ASCII letters, digits and + # . (for c++, c#, .net) joined by single hyphens.
 * The V25 migration and the frontend {@code normalizeTag} apply the same rules; keep the three in sync.
 */
public final class TagNames {

    public static final int MAX_LENGTH = 30;
    public static final int MAX_PER_BLOG = 5;

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[\\s_/]+");
    private static final Pattern NOT_ALLOWED = Pattern.compile("[^a-z0-9+#.-]");
    private static final Pattern HYPHENS = Pattern.compile("-{2,}");
    private static final Pattern EDGES = Pattern.compile("^[-.]+|[-.]+$");

    private TagNames() {}

    /** The stored form of a tag, or "" when nothing usable is left. */
    public static String normalize(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT).replace('đ', 'd');
        // "lập trình" → "lap trinh": accents are dropped rather than the letters
        s = COMBINING_MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        s = SEPARATORS.matcher(s).replaceAll("-");
        s = NOT_ALLOWED.matcher(s).replaceAll("");
        s = HYPHENS.matcher(s).replaceAll("-");
        return EDGES.matcher(s).replaceAll("");
    }

    public static boolean isValid(String normalized) {
        return normalized != null && !normalized.isEmpty() && normalized.length() <= MAX_LENGTH;
    }
}

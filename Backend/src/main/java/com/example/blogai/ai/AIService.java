package com.example.blogai.ai;

import com.example.blogai.ai.dto.AIPrePublishReviewResponse;
import com.example.blogai.ai.dto.ModerationVerdict;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * Builds every AI prompt as: guidance (admin-editable, {@link AiPromptService}) + output contract
 * (fixed here, because the code parses the reply) + the user's data (docs/admin-roadmap.md §2.2).
 * The "system" prompt is sent as the system message of every call.
 */
@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@Slf4j
public class AIService {

    AIProviderService aiproviderService;
    AiPromptService promptService;
    ObjectMapper objectMapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    // ── output contracts (never editable) ───────────────────────

    static final String TITLES_CONTRACT = """
            Generate exactly 4 titles.
            Return ONLY a JSON array of 4 strings, no explanation, no markdown backticks.
            Example: ["Title 1", "Title 2", "Title 3", "Title 4"]""";

    static final String SUMMARY_CONTRACT = """
            Keep it under 200 characters.
            Return ONLY the summary text, no explanation, no quotes.""";

    static final String REWRITE_CONTRACT = """
            Return ONLY the resulting text, no explanation, no quotes, no preamble.""";

    static final String REVIEW_CONTRACT = """
            Return ONLY valid JSON, no markdown, no explanation, in EXACTLY this shape:
            {
              "readability": {"score": 0, "suggestion": "..."},
              "seo": {"score": 0, "suggestion": "..."},
              "engagement": {"score": 0, "suggestion": "..."},
              "summaryQuality": {"score": 0, "suggestion": "..."}
            }""";

    static final String MODERATION_CONTRACT = """
            Return ONLY valid JSON, no markdown, no explanation, in EXACTLY this shape:
            {"verdict": "OK" | "REVIEW" | "BLOCK",
             "categories": [zero or more of "HATE", "HARASSMENT", "SEXUAL", "VIOLENCE", "SELF_HARM", "ILLEGAL", "SPAM", "PERSONAL_DATA"],
             "confidence": a number from 0 to 1 (how sure you are of the verdict),
             "evidence": "a short quote from the story that breaks the rules, or empty",
             "reason": "one sentence"}""";

    /** What the code appends after the guidance of {@code key}; shown read-only to admins. */
    public static String contractOf(AiPromptKey key) {
        return switch (key) {
            case SYSTEM -> "";
            case TITLES -> TITLES_CONTRACT;
            case SUMMARY -> SUMMARY_CONTRACT;
            case REVIEW_PREPUBLISH -> REVIEW_CONTRACT;
            case MODERATION -> MODERATION_CONTRACT;
            default -> REWRITE_CONTRACT + "\n(+ a length limit for the field: title, summary or content)";
        };
    }

    // ── features ────────────────────────────────────────────────

    public List<String> generateTitles(String content) {
        return generateTitles(content, null);
    }

    public String generateSummary(String content) {
        return generateSummary(content, null);
    }

    public String rewriteText(String text, String instruction, String fieldType) {
        AiPromptKey key = AiPromptKey.forRewriteInstruction(instruction).orElse(null);
        if (key == null) return text; // unknown instruction: unchanged, as before
        return rewriteText(key, text, fieldType, null, null);
    }

    public AIPrePublishReviewResponse reviewPrePublish(String title, String summary, String content) {
        return reviewPrePublish(title, summary, content, null);
    }

    public ModerationVerdict moderate(String title, String summary, String content) {
        return moderate(title, summary, content, null);
    }

    /**
     * Admin "Try it" (§2.5): runs {@code key}'s feature with {@code guidance} instead of the saved text.
     * Returns the parsed result (list, string, review, verdict) so the admin sees what users would get.
     * For the system prompt it runs "Improve" with the new system message.
     */
    public Object preview(AiPromptKey key, String guidance, String sample, String title, String summary, String fieldType) {
        String g = AiPromptService.validate(guidance);
        String text = sample == null ? "" : sample;
        return switch (key) {
            case SYSTEM -> rewriteText(AiPromptKey.REWRITE_IMPROVE, text, fieldType, null, g);
            case TITLES -> generateTitles(text, g);
            case SUMMARY -> generateSummary(text, g);
            case REVIEW_PREPUBLISH -> reviewPrePublish(title, summary, text, g);
            case MODERATION -> moderate(title, summary, text, g);
            default -> rewriteText(key, text, fieldType, g, null);
        };
    }

    // ── implementations (guidance == null → the one in force) ───

    private List<String> generateTitles(String content, String guidance) {
        String prompt = compose(AiPromptKey.TITLES, guidance, TITLES_CONTRACT,
                "Blog content:\n" + truncate(content, 3000));
        String result = call(AiPromptKey.TITLES, prompt, null);
        try {
            return objectMapper.readValue(stripCodeFence(result), new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.error("Generate titles: reply is not a JSON array");
            throw new AppException(ErrorCode.AI_REPLY_INVALID);
        }
    }

    private String generateSummary(String content, String guidance) {
        String prompt = compose(AiPromptKey.SUMMARY, guidance, SUMMARY_CONTRACT,
                "Blog content:\n" + truncate(content, 3000));
        return call(AiPromptKey.SUMMARY, prompt, null);
    }

    private String rewriteText(AiPromptKey key, String text, String fieldType, String guidance, String systemOverride) {
        String contract = REWRITE_CONTRACT + lengthConstraint(fieldType);
        String prompt = compose(key, guidance, contract, "Text: " + truncate(text, 2000));
        return call(key, prompt, systemOverride);
    }

    private AIPrePublishReviewResponse reviewPrePublish(String title, String summary, String content, String guidance) {
        String data = "Title: " + orPlaceholder(title, "(no title)")
                + "\n\nSummary: " + orPlaceholder(summary, "(no summary)")
                + "\n\nContent: " + truncate(content, 4000);
        String prompt = compose(AiPromptKey.REVIEW_PREPUBLISH, guidance, REVIEW_CONTRACT, data);
        String result = call(AiPromptKey.REVIEW_PREPUBLISH, prompt, null);
        try {
            return objectMapper.readValue(stripCodeFence(result), AIPrePublishReviewResponse.class);
        } catch (Exception e) {
            log.error("Pre-publish review: reply is not the expected JSON");
            throw new AppException(ErrorCode.AI_REPLY_INVALID);
        }
    }

    private ModerationVerdict moderate(String title, String summary, String content, String guidance) {
        String data = "Title: " + orPlaceholder(title, "(no title)")
                + "\n\nSummary: " + orPlaceholder(summary, "(no summary)")
                + "\n\nStory:\n" + truncate(content, 8000);
        String prompt = compose(AiPromptKey.MODERATION, guidance, MODERATION_CONTRACT, data);
        String result = call(AiPromptKey.MODERATION, prompt, null);
        try {
            ModerationVerdict v = objectMapper.readValue(stripCodeFence(result), ModerationVerdict.class);
            if (v.getVerdict() == null) throw new IllegalArgumentException("no verdict");
            return v.normalized();
        } catch (Exception e) {
            log.error("Moderation: reply is not the expected JSON");
            throw new AppException(ErrorCode.AI_REPLY_INVALID);
        }
    }

    // ── helpers ─────────────────────────────────────────────────

    private String compose(AiPromptKey key, String guidanceOverride, String contract, String data) {
        String guidance = guidanceOverride != null ? guidanceOverride : promptService.guidance(key);
        return guidance + "\n\n" + contract + "\n\n" + data;
    }

    private String call(AiPromptKey key, String prompt, String systemOverride) {
        String system = systemOverride != null ? systemOverride : promptService.guidance(AiPromptKey.SYSTEM);
        return aiproviderService.chat(key.key(), system, prompt);
    }

    /** Models sometimes wrap JSON in ```json … ``` despite the contract. */
    static String stripCodeFence(String s) {
        if (s == null) return "";
        String t = s.strip();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) t = t.substring(firstNewline + 1, lastFence).strip();
        }
        return t;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.substring(0, Math.min(s.length(), max));
    }

    private static String orPlaceholder(String s, String placeholder) {
        return s == null || s.isBlank() ? placeholder : s;
    }

    /** Length limit per field, matching the frontend's maxLength. */
    private static String lengthConstraint(String fieldType) {
        if (fieldType == null) return "";
        return switch (fieldType) {
            case "title" -> "\nIMPORTANT: Keep the result under 120 characters (roughly 15-20 words): this is a blog title and must stay short and punchy.";
            case "summary" -> "\nIMPORTANT: Keep the result under 300 characters (roughly 40-50 words): this is a blog summary shown as a short preview.";
            case "content" -> "\nIMPORTANT: Keep the result proportional to the original text's length; do not produce an excessively long block unless the instruction is explicitly to expand.";
            default -> "";
        };
    }
}

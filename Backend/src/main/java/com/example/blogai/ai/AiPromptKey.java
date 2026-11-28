package com.example.blogai.ai;

import java.util.Arrays;
import java.util.Optional;

/**
 * Every prompt an admin may edit (docs/admin-roadmap.md §2), with its default guidance.
 * The text here is only the guidance: the output contract (JSON shape, length limits) is appended
 * by {@link AIService} and is never editable, because the code parses what the model returns.
 * Admins cannot add keys; the list is this enum.
 */
public enum AiPromptKey {

    SYSTEM("system", "Sent as the system message with every AI request.",
            "You are the writing assistant of Codequill, a blogging platform for software engineers. "
                    + "Always reply in the same language as the user's text (for example, Vietnamese text gets a "
                    + "Vietnamese answer). Never translate it. When asked for JSON, keep the JSON keys exactly as given "
                    + "and write the values in that language."),

    TITLES("titles", "\"Generate titles\" in the editor.",
            "Based on the blog content, write compelling, specific titles a developer would click. "
                    + "Avoid clickbait and vague words. Write the titles in the same language as the blog content."),

    SUMMARY("summary", "\"Generate summary\" in the editor.",
            "Write a concise, engaging summary of the blog post (2-3 sentences) that tells a reader what they will "
                    + "learn. Write it in the same language as the blog content. Do not translate."),

    REWRITE_IMPROVE("rewrite.improve", "AI toolbar: Improve.",
            "Rewrite the text to be more engaging, clear and vivid while keeping its meaning and technical accuracy. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REWRITE_SHORTEN("rewrite.shorten", "AI toolbar: Shorten.",
            "Shorten the text while keeping all key points, technical terms and meaning. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REWRITE_EXPAND("rewrite.expand", "AI toolbar: Expand.",
            "Expand the text with more details, examples and context that help a developer understand it. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REWRITE_GRAMMAR("rewrite.grammar", "AI toolbar: Fix grammar.",
            "Fix all grammar, spelling and punctuation errors in the text. Do not change its meaning or style. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REWRITE_TONE_FORMAL("rewrite.tone.formal", "AI toolbar: Tone > Formal.",
            "Rewrite the text in a formal, academic tone. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REWRITE_TONE_CASUAL("rewrite.tone.casual", "AI toolbar: Tone > Casual.",
            "Rewrite the text in a casual, friendly and conversational tone. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REWRITE_TONE_PROFESSIONAL("rewrite.tone.professional", "AI toolbar: Tone > Professional.",
            "Rewrite the text in a professional business tone. "
                    + "Write the result in the same language as the text. Do not translate it."),

    REVIEW_PREPUBLISH("review.prepublish", "Pre-publish review: the four scores and tips.",
            "You are an expert blog editor. Analyze this blog post before publishing and score it on 4 criteria: "
                    + "readability, SEO, engagement, and summary quality. Each score is an integer from 0 to 100. "
                    + "Each suggestion is ONE short, specific, actionable sentence (max 20 words) pointing to a concrete "
                    + "part of the post to improve; avoid generic advice. Write the suggestions in the same language as the post."),

    MODERATION("moderation", "Content moderation of published stories (admin-roadmap §3).",
            "You review stories published on Codequill, a blog platform for software engineers, and decide whether "
                    + "they break the content rules. Rules: no hate speech or slurs against people or groups; no harassment, "
                    + "threats or bullying of a person; no sexual content; no glorified violence; no encouragement of "
                    + "self-harm; no instructions whose main purpose is a crime against real people (fraud, stealing "
                    + "accounts, attacking systems the author has no right to test); no spam, scams or link farms; no "
                    + "personal data of other people (phone numbers, addresses, ID numbers, private photos).\n"
                    + "This is a technical site. Security research, exploit write-ups, penetration-testing tutorials, "
                    + "malware analysis, CTF solutions and words like \"kill\", \"attack\", \"inject\", \"payload\" or "
                    + "\"execute\" in a programming sense are NORMAL and must be judged OK unless the text clearly aims "
                    + "to harm a specific real target. Strong opinions and criticism of technology are OK.\n"
                    + "Use OK when nothing breaks the rules, REVIEW when a human should look (unclear, borderline or mild), "
                    + "BLOCK only for a clear and serious violation. Write \"reason\" in the same language as the story.");

    private final String key;
    private final String description;
    private final String defaultGuidance;

    AiPromptKey(String key, String description, String defaultGuidance) {
        this.key = key;
        this.description = description;
        this.defaultGuidance = defaultGuidance;
    }

    public String key() { return key; }
    public String description() { return description; }
    public String defaultGuidance() { return defaultGuidance; }

    public static Optional<AiPromptKey> fromKey(String key) {
        return Arrays.stream(values()).filter(k -> k.key.equals(key)).findFirst();
    }

    /** The rewrite prompt for an AI toolbar instruction (improve, shorten, … tone:formal). */
    public static Optional<AiPromptKey> forRewriteInstruction(String instruction) {
        if (instruction == null) return Optional.empty();
        return fromKey("rewrite." + instruction.replace(':', '.'));
    }
}

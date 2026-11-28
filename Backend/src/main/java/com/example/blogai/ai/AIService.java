package com.example.blogai.ai;

import com.example.blogai.ai.dto.AIPrePublishReviewResponse;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@Slf4j
public class AIService {

    AIProviderService aiproviderService;
    ObjectMapper objectMapper = new ObjectMapper();

    public List<String> generateTitles(String content) {
        String prompt = """
                Based on this blog content, generate exactly 4 compelling blog titles.
                Write the titles in the same language as the blog content. Do not translate.
                Return ONLY a JSON array of 4 strings, no explanation, no markdown backticks.
                Example: ["Title 1", "Title 2", "Title 3", "Title 4"]
                
                Blog content:
                %s
                """.formatted(content.substring(0, Math.min(content.length(), 3000)));
        try {
            String result = aiproviderService.chat(prompt);
            return objectMapper.readValue(result, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.error("Generate titles error: ", e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    public String generateSummary(String content) {
        String prompt = """
                Write a concise, engaging summary (2-3 sentences, max 200 characters) for this blog post.
                Write it in the same language as the blog content. Do not translate.
                Return ONLY the summary text, no explanation, no quotes.
                
                Blog content:
                %s
                """.formatted(content.substring(0, Math.min(content.length(), 3000)));

        return aiproviderService.chat(prompt);
    }

    public String rewriteText(String text, String instruction, String fieldType) {
        String prompt = buildRewritePrompt(text, instruction, fieldType);
        return aiproviderService.chat(prompt);
    }

    /** Repeated in each prompt on top of the system message (audit 28/11 M-6). */
    static final String SAME_LANGUAGE = "Write the result in the same language as the text. Do not translate it.";

    private String buildRewritePrompt(String text, String instruction, String fieldType) {
        String safeText = text.substring(0, Math.min(text.length(), 2000));
        String lengthConstraint = getLengthConstraint(fieldType);

        return switch (instruction) {
            case "improve" -> """
                Rewrite the following text to be more engaging, compelling and vivid.
                %s
                %s
                Return ONLY the rewritten text, no explanation, no quotes, no preamble.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            case "shorten" -> """
                Shorten the following text while keeping all key points and meaning.
                %s
                %s
                Return ONLY the shortened text, no explanation.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            case "expand" -> """
                Expand the following text with more details, examples, and context.
                %s
                %s
                Return ONLY the expanded text, no explanation.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            case "tone:formal" -> """
                Rewrite the following text in a formal, academic tone.
                %s
                %s
                Return ONLY the rewritten text, no explanation.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            case "tone:casual" -> """
                Rewrite the following text in a casual, friendly and conversational tone.
                %s
                %s
                Return ONLY the rewritten text, no explanation.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            case "tone:professional" -> """
                Rewrite the following text in a professional business tone.
                %s
                %s
                Return ONLY the rewritten text, no explanation.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            case "grammar" -> """
                Fix all grammar, spelling, and punctuation errors in the following text.
                %s
                %s
                Return ONLY the corrected text, no explanation, no changes to meaning or style.
                
                Text: %s
                """.formatted(lengthConstraint, SAME_LANGUAGE, safeText);
            default -> safeText;
        };
    }

    // ── Giới hạn độ dài theo field, khớp với maxLength thực tế ở frontend ──
    private String getLengthConstraint(String fieldType) {
        if (fieldType == null) return "";
        return switch (fieldType) {
            case "title" -> "IMPORTANT: Keep the result under 120 characters (roughly 15-20 words) — this is a blog title and must stay short and punchy.";
            case "summary" -> "IMPORTANT: Keep the result under 300 characters (roughly 40-50 words) — this is a blog summary shown as a short preview.";
            case "content" -> "IMPORTANT: Keep the result reasonably proportional to the original text's length — do not produce an excessively long block unless the instruction is explicitly to expand.";
            default -> "";
        };
    }

    public AIPrePublishReviewResponse reviewPrePublish(String title, String summary, String content) {
        String safeContent = content.substring(0, Math.min(content.length(), 4000));
        String prompt = """
            You are an expert blog editor. Analyze this blog post before publishing
            and score it on 4 criteria: readability, SEO, engagement, and summary quality.
            
            For each criteria give:
            - score: integer from 0 to 100
            - suggestion: ONE short, specific, actionable sentence (max 20 words) pointing to a concrete part of the post to improve. Avoid generic advice.
              Write the suggestions in the same language as the post.
            
            Return ONLY valid JSON, no markdown, no explanation, in EXACTLY this shape:
            {
              "readability": {"score": 0, "suggestion": "..."},
              "seo": {"score": 0, "suggestion": "..."},
              "engagement": {"score": 0, "suggestion": "..."},
              "summaryQuality": {"score": 0, "suggestion": "..."}
            }
            
            Title: %s
            
            Summary: %s
            
            Content: %s
            """.formatted(
                title == null || title.isBlank() ? "(no title)" : title,
                summary == null || summary.isBlank() ? "(no summary)" : summary,
                safeContent
        );

        try {
            String result = aiproviderService.chat(prompt);
            return objectMapper.readValue(result, AIPrePublishReviewResponse.class);
        } catch (Exception e) {
            log.error("Pre-publish review error: ", e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }
}
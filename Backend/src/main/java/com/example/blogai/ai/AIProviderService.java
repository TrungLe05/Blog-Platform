package com.example.blogai.ai;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * One OpenRouter chat/completions call. The system message and the prompt come from {@link AIService}
 * (guidance editable by admins, docs/admin-roadmap.md §2). Each call is timed as
 * {@code codequill_ai_requests} by feature and outcome (§4.2).
 */
@Service
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class AIProviderService {

    MeterRegistry meterRegistry;

    @Value("${openrouter.api.key}")
    @NonFinal
    String apiKey;

    @Value("${openrouter.model:deepseek/deepseek-v4-flash}")
    @NonFinal
    String model;

    // No startup log of the key: it leaked a prefix and crashed on keys shorter than 10 chars.
    OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build();

    ObjectMapper objectMapper = new ObjectMapper();

    /** The model name sent to OpenRouter; stored on moderation reports. */
    public String model() {
        return model;
    }

    /**
     * @param feature metric tag, e.g. "rewrite.improve" or "moderation"
     * @param system  the system message (the admin-editable "system" prompt)
     * @param prompt  guidance + output contract + the user's data
     */
    public String chat(String feature, String system, String prompt) {
        Timer.Sample sample = Timer.start(meterRegistry);
        String outcome = "error";
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", system),
                            Map.of("role", "user", "content", prompt)
                    )
            ));

            Request request = new Request.Builder()
                    .url("https://openrouter.ai/api/v1/chat/completions")
                    .post(RequestBody.create(body, MediaType.get("application/json")))
                    .addHeader("Authorization", "Bearer " + apiKey)
                    .addHeader("Content-Type", "application/json")
                    .build();

            try (Response response = client.newCall(request).execute()) {
                String responseBody = response.body().string();
                // never log the completion itself: it contains the user's draft
                log.debug("OpenRouter response: HTTP {}, {} chars", response.code(), responseBody.length());

                JsonNode root = objectMapper.readTree(responseBody);

                if (root.has("error")) {
                    log.error("OpenRouter error: {}", root.path("error").path("message").asText());
                    throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
                }

                String content = root.path("choices").get(0)
                        .path("message")
                        .path("content").asText();
                outcome = "ok";
                return content;
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            log.error("AI Provider error: ", e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        } finally {
            sample.stop(Timer.builder("codequill.ai.requests")
                    .description("OpenRouter calls by feature and outcome")
                    .tag("feature", feature)
                    .tag("outcome", outcome)
                    .register(meterRegistry));
        }
    }
}

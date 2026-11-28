package com.example.blogai.ai;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;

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

@Service
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class AIProviderService {

    @Value("${openrouter.api.key}")
    @NonFinal
    String apiKey;
    // No startup log of the key: it leaked a prefix and crashed on keys shorter than 10 chars.
    OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build();

    ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Sent with every request: writers use Vietnamese as well as English, and "Improve" used to
     * answer a Vietnamese summary in English (audit 28/11 M-6).
     */
    static final String SYSTEM_PROMPT = "You are the writing assistant of a blogging platform. "
            + "Always reply in the same language as the user's text (for example, Vietnamese text gets a Vietnamese answer). "
            + "Never translate it. When asked for JSON, keep the JSON keys exactly as given and write the values in that language.";

    public String chat(String prompt) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "model", "deepseek/deepseek-v4-flash",
                    "messages", List.of(
                            Map.of("role", "system", "content", SYSTEM_PROMPT),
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

                return root.path("choices").get(0)
                        .path("message")
                        .path("content").asText();
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            log.error("AI Provider error: ", e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }
}

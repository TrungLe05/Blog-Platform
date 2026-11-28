package com.example.blogai.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Configuration
public class CorsConfig {

    /** Used when ALLOWED_ORIGINS is missing or blank, so local dev never ends up allowing nothing. */
    static final List<String> DEFAULT_ORIGIN_PATTERNS = List.of("http://localhost:*", "http://127.0.0.1:*");

    @Value("${allowed.origins:}")
    private String allowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Patterns (vd "http://localhost:*", "http://192.168.*.*:*") thay vì so khớp
        // chính xác: Vite đổi port khi 5173 bận và dev hay mở bằng 127.0.0.1 / IP LAN.
        // Vẫn dùng được với allowCredentials(true), khác với allowedOrigins("*").
        config.setAllowedOriginPatterns(resolveOriginPatterns(allowedOrigins));

        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("*"));

        // BẮT BUỘC cho cookie cross-site (SameSite=None) hoạt động — không được
        // dùng chung với allowedOrigins("*"), phải là danh sách domain cụ thể.
        config.setAllowCredentials(true);

        // Cache preflight (OPTIONS) ở trình duyệt để giảm số lần gọi OPTIONS lặp lại.
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * Comma-separated patterns, trimmed. An env var that exists but is empty (e.g. "ALLOWED_ORIGINS=")
     * overrides the yaml default with "", which used to leave the list empty and reject every
     * cross-origin request with 403 "Invalid CORS request".
     */
    public static List<String> resolveOriginPatterns(String raw) {
        List<String> origins = raw == null ? List.of() : Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        if (origins.isEmpty()) {
            log.warn("allowed.origins (ALLOWED_ORIGINS) is empty; falling back to {}", DEFAULT_ORIGIN_PATTERNS);
            return DEFAULT_ORIGIN_PATTERNS;
        }
        log.info("CORS allowed origin patterns: {}", origins);
        return origins;
    }
}

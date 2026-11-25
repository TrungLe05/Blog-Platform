package com.example.blogai.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

@Configuration
public class CorsConfig {

    @Value("${allowed.origins}")
    private String allowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // Trim để tránh lỗi ngầm nếu property có khoảng trắng sau dấu phẩy,
        // ví dụ "https://a.com, https://b.com" -> phần tử thứ 2 sẽ không khớp
        // origin thực tế nếu không trim, khiến CORS fail âm thầm.
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        config.setAllowedOrigins(origins);

        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("*"));

        // BẮT BUỘC cho cookie cross-site (SameSite=None) hoạt động — không được
        // dùng chung với allowedOrigins("*"), phải là danh sách domain cụ thể.
        config.setAllowCredentials(true);

        // Cache preflight (OPTIONS) response ở trình duyệt để giảm số lần gọi
        // OPTIONS lặp lại không cần thiết, không ảnh hưởng tới OAuth2 cookie fix
        // nhưng nên có cho production.
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
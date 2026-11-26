package com.example.blogai.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    @Test
    void emptyOrBlankValueFallsBackToLocalhostPatterns() {
        assertThat(CorsConfig.resolveOriginPatterns("")).isEqualTo(CorsConfig.DEFAULT_ORIGIN_PATTERNS);
        assertThat(CorsConfig.resolveOriginPatterns(" , ")).isEqualTo(CorsConfig.DEFAULT_ORIGIN_PATTERNS);
        assertThat(CorsConfig.resolveOriginPatterns(null)).isEqualTo(CorsConfig.DEFAULT_ORIGIN_PATTERNS);
    }

    @Test
    void listIsSplitAndTrimmed() {
        assertThat(CorsConfig.resolveOriginPatterns("https://a.com, http://192.168.*.*:*"))
                .containsExactly("https://a.com", "http://192.168.*.*:*");
    }
}

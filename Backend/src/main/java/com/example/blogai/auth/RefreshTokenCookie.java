package com.example.blogai.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The refresh token only ever travels in this httpOnly cookie, never in a response body,
 * so page scripts (and therefore XSS) cannot read it. Used by every login path.
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "refreshToken";

    private final Duration maxAge;

    public RefreshTokenCookie(@Value("${jwt.refresh-expiration}") long refreshExpirationSeconds) {
        this.maxAge = Duration.ofSeconds(refreshExpirationSeconds);
    }

    public void write(HttpServletResponse response, String refreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, build(refreshToken, maxAge).toString());
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, build("", Duration.ZERO).toString());
    }

    private static ResponseCookie build(String value, Duration maxAge) {
        // SameSite=None + Secure: frontend and API may live on different sites in prod.
        // Browsers accept Secure cookies on http://localhost, but not on a plain-http LAN IP.
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("None")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}

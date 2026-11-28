package com.example.blogai.security.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window counters for the public auth endpoints (audit 28/11 S-2). The app runs as a
 * single instance, so the counters live in memory; a restart resets them.
 *
 * <ul>
 *   <li>login: {@code login-per-email} attempts per 15 min for one email, {@code login-per-ip} per minute for one IP;
 *       a successful login clears the email counter</li>
 *   <li>register: {@code register-per-ip} per hour for one IP</li>
 *   <li>resend verification email: {@code resend-per-email} per hour for one email</li>
 *   <li>admin prompt preview: {@code ai-preview-per-hour} per admin; story reports and appeals:
 *       {@code reports-per-hour} per user (docs/admin-roadmap.md)</li>
 * </ul>
 * The client IP is {@code request.getRemoteAddr()}; in prod {@code forward-headers-strategy: framework}
 * fills it from Caddy's X-Forwarded-For.
 */
@Component
public class AuthRateLimiter {

    private static final Duration LOGIN_EMAIL_WINDOW = Duration.ofMinutes(15);
    private static final Duration LOGIN_IP_WINDOW = Duration.ofMinutes(1);
    private static final Duration REGISTER_IP_WINDOW = Duration.ofHours(1);
    private static final Duration RESEND_WINDOW = Duration.ofHours(1);
    private static final Duration HOUR = Duration.ofHours(1);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long startMillis, long windowMillis, int count) {
        boolean expired(long now) { return now - startMillis >= windowMillis; }
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    @Value("${app.rate-limit.enabled:true}")
    boolean enabled;
    @Value("${app.rate-limit.login-per-email:5}")
    int loginPerEmail;
    @Value("${app.rate-limit.login-per-ip:20}")
    int loginPerIp;
    @Value("${app.rate-limit.register-per-ip:5}")
    int registerPerIp;
    @Value("${app.rate-limit.resend-per-email:3}")
    int resendPerEmail;
    @Value("${app.rate-limit.ai-preview-per-hour:30}")
    int aiPreviewPerHour;
    @Value("${app.rate-limit.reports-per-hour:10}")
    int reportsPerHour;

    public AuthRateLimiter() {
        this(Clock.systemUTC());
    }

    AuthRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public void checkLogin(String ip, String email) {
        hit("login-ip:" + ip, loginPerIp, LOGIN_IP_WINDOW);
        hit("login-email:" + normalize(email), loginPerEmail, LOGIN_EMAIL_WINDOW);
    }

    public void loginSucceeded(String email) {
        windows.remove("login-email:" + normalize(email));
    }

    public void checkRegister(String ip) {
        hit("register-ip:" + ip, registerPerIp, REGISTER_IP_WINDOW);
    }

    public void checkResendVerification(String ip, String email) {
        hit("resend-ip:" + ip, resendPerEmail * 3, RESEND_WINDOW);
        hit("resend-email:" + normalize(email), resendPerEmail, RESEND_WINDOW);
    }

    /** Admin "Try it" on a prompt: each call is a paid model request (admin-roadmap §2.5). */
    public void checkAiPreview(String adminId) {
        hit("ai-preview:" + adminId, aiPreviewPerHour, HOUR);
    }

    /** Reporting stories and appealing (admin-roadmap §3.5). */
    public void checkReport(String userId) {
        hit("report-user:" + userId, reportsPerHour, HOUR);
    }

    private void hit(String key, int limit, Duration window) {
        if (!enabled) return;
        long now = clock.millis();
        long windowMillis = window.toMillis();
        Window w = windows.compute(key, (k, old) ->
                old == null || old.expired(now)
                        ? new Window(now, windowMillis, 1)
                        : new Window(old.startMillis(), windowMillis, old.count() + 1));
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(e -> e.getValue().expired(now));
        }
        if (w.count() > limit) {
            long retryAfterMillis = w.startMillis() + windowMillis - now;
            throw new RateLimitExceededException(Math.max(1, (retryAfterMillis + 999) / 1000),
                    key.substring(0, key.indexOf(':')));
        }
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

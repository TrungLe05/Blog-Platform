package com.example.blogai.security.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Audit 28/11 S-2: fixed windows, reset on success, Retry-After = time left in the window. */
class AuthRateLimiterTest {

    private MutableClock clock;
    private AuthRateLimiter limiter;

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-11-28T00:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        limiter = new AuthRateLimiter(clock);
        ReflectionTestUtils.setField(limiter, "enabled", true);
        ReflectionTestUtils.setField(limiter, "loginPerEmail", 5);
        ReflectionTestUtils.setField(limiter, "loginPerIp", 20);
        ReflectionTestUtils.setField(limiter, "registerPerIp", 5);
        ReflectionTestUtils.setField(limiter, "resendPerEmail", 3);
    }

    @Test
    void sixthLoginForOneEmailIsBlockedUntilTheWindowEnds() {
        for (int i = 0; i < 5; i++) limiter.checkLogin("1.1.1." + i, "A@x.dev");
        RateLimitExceededException e = catchThrowableOfType(RateLimitExceededException.class,
                () -> limiter.checkLogin("1.1.1.9", "a@x.dev "));
        assertThat(e.getRetryAfterSeconds()).isEqualTo(15 * 60);

        clock.advance(Duration.ofMinutes(15));
        limiter.checkLogin("1.1.1.9", "a@x.dev"); // new window
    }

    @Test
    void successfulLoginClearsTheEmailCounter() {
        for (int i = 0; i < 5; i++) limiter.checkLogin("2.2.2." + i, "b@x.dev");
        limiter.loginSucceeded("b@x.dev");
        limiter.checkLogin("2.2.2.9", "b@x.dev");
    }

    @Test
    void registerIsLimitedPerIp() {
        for (int i = 0; i < 5; i++) limiter.checkRegister("3.3.3.3");
        assertThatThrownBy(() -> limiter.checkRegister("3.3.3.3")).isInstanceOf(RateLimitExceededException.class);
        limiter.checkRegister("3.3.3.4");
    }

    @Test
    void disabledLimiterNeverBlocks() {
        ReflectionTestUtils.setField(limiter, "enabled", false);
        for (int i = 0; i < 50; i++) limiter.checkRegister("4.4.4.4");
    }
}

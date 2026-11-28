package com.example.blogai.security.ratelimit;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import lombok.Getter;

/** 429 with a Retry-After header (see GlobalExceptionHandler). Never 401: the client refreshes on 401. */
@Getter
public class RateLimitExceededException extends AppException {
    private final long retryAfterSeconds;
    /** Which limit was hit (login-ip, register-ip, report-user…); the metric tag. */
    private final String scope;

    public RateLimitExceededException(long retryAfterSeconds) {
        this(retryAfterSeconds, "unknown");
    }

    public RateLimitExceededException(long retryAfterSeconds, String scope) {
        super(ErrorCode.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
        this.scope = scope;
    }
}

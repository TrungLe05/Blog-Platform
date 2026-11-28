package com.example.blogai.security.ratelimit;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import lombok.Getter;

/** 429 with a Retry-After header (see GlobalExceptionHandler). Never 401: the client refreshes on 401. */
@Getter
public class RateLimitExceededException extends AppException {
    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super(ErrorCode.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}

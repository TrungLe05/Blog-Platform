package com.example.blogai.common.exception;

import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.security.ratelimit.RateLimitExceededException;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Every error answers with the HTTP status declared on its {@link ErrorCode}
 * (it used to be 400 for everything, audit M-9) and the usual {code, message} body.
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    private static ResponseEntity<ApiResponse<Void>> respond(ErrorCode code) {
        ApiResponse<Void> response = new ApiResponse<>();
        response.setCode(code.getCode());
        response.setMessage(code.getMessage());
        return ResponseEntity.status(code.getHttpStatus()).body(response);
    }

    /** 429 + Retry-After for the auth rate limits (audit 28/11 S-2). */
    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handlingRateLimit(RateLimitExceededException e) {
        // codequill_rate_limited_total{scope=...} (admin-roadmap §4.2)
        io.micrometer.core.instrument.Metrics.counter("codequill.rate.limited", "scope", e.getScope()).increment();
        ResponseEntity<ApiResponse<Void>> base = respond(ErrorCode.TOO_MANY_REQUESTS);
        return ResponseEntity.status(base.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(base.getBody());
    }

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<Void>> handlingAppException(AppException e) {
        ErrorCode code = e.getErrorCode() != null ? e.getErrorCode() : ErrorCode.UNCATEGORIZED_EXCEPTION;
        return respond(code);
    }

    /** @PreAuthorize failures; without this they fell into the RuntimeException handler. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handlingAccessDenied(AccessDeniedException e) {
        return respond(ErrorCode.FORBIDDEN);
    }

    /** Bean-validation messages are ErrorCode names; anything else becomes INVALID_REQUEST. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handlingMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getFieldError();
        ErrorCode code = ErrorCode.INVALID_REQUEST;
        if (fieldError != null && fieldError.getDefaultMessage() != null) {
            try {
                code = ErrorCode.valueOf(fieldError.getDefaultMessage());
            } catch (IllegalArgumentException ignored) {
                // default message is not one of our codes (e.g. a built-in constraint message)
            }
        }
        return respond(code);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
    })
    public ResponseEntity<ApiResponse<Void>> handlingBadRequest(Exception e) {
        return respond(ErrorCode.INVALID_REQUEST);
    }

    /** Constraint violations are not always duplicate emails (that's checked explicitly in AuthService). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handlingDataIntegrityViolationException(DataIntegrityViolationException e) {
        log.warn("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
        return respond(ErrorCode.DATA_CONFLICT);
    }

    /** Two writers saved the same row at once (e.g. an AI prompt). */
    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handlingOptimisticLock(Exception e) {
        return respond(ErrorCode.DATA_CONFLICT);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        return respond(ErrorCode.FILE_TOO_LARGE);
    }

    /** Unexpected failures: 500, logged with the stack trace instead of silently returning 400. */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handlingRuntimeException(RuntimeException e) {
        log.error("Unhandled exception", e);
        return respond(ErrorCode.UNCATEGORIZED_EXCEPTION);
    }
}

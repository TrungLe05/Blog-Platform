package com.example.blogai.user;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.user.entity.User;

import com.nimbusds.jwt.JWTClaimsSet;

import java.time.Instant;

/**
 * The one place that decides whether an account may get in (docs/admin-roadmap.md §1.1).
 * Used by login, OTP, refresh, OAuth2, the REST filter and the STOMP interceptor, so a suspension
 * takes effect on every path, including sessions that are already open.
 */
public final class AccountAccess {

    private AccountAccess() {}

    /** For the sign-in paths: a suspended account gets ACCOUNT_SUSPENDED (403). */
    public static void requireCanSignIn(User user) {
        if (user.isSuspendedAt(Instant.now())) {
            throw new AppException(ErrorCode.ACCOUNT_SUSPENDED);
        }
    }

    /** For an already issued token: the account is not suspended and the token is not older than the cut-off. */
    public static boolean allowsToken(User user, JWTClaimsSet claims) {
        return !user.isSuspendedAt(Instant.now()) && user.acceptsTokenIssuedAt(claims.getIssueTime());
    }
}

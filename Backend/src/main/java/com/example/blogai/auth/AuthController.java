package com.example.blogai.auth;

import com.example.blogai.auth.dto.AuthResponse;
import com.example.blogai.auth.dto.IntrospectResponse;
import com.example.blogai.auth.dto.IntrospectTokenRequest;
import com.example.blogai.auth.dto.LoginRequest;
import com.example.blogai.auth.dto.RegisterRequest;
import com.example.blogai.auth.dto.VerifyLoginOtpRequest;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.security.oauth2.OAuthExchangeStore;
import com.example.blogai.security.ratelimit.AuthRateLimiter;
import com.example.blogai.user.UserService;
import com.example.blogai.user.dto.ChangePasswordRequest;
import com.example.blogai.user.dto.UpdateProfileRequest;
import com.example.blogai.user.dto.UserResponse;
import com.example.blogai.user.entity.User;

import io.micrometer.core.instrument.Metrics;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    AuthService authService;

    UserService userService;

    OAuthExchangeStore oAuthExchangeStore;

    RefreshTokenCookie refreshTokenCookie;

    EmailVerificationService emailVerificationService;

    AuthRateLimiter rateLimiter;

    @NonFinal
    String emailClaim = "email";

    @PostMapping("/oauth2/exchange")
    public ApiResponse<Map<String, String>> exchange(@RequestBody Map<String, String> body, HttpServletResponse response) {
        String code = body.get("code");
        OAuthExchangeStore.Entry entry = oAuthExchangeStore.consume(code);

        if (entry == null) {
            throw new AppException(ErrorCode.CODE_EXPIRED);
        }

        if (entry.requires2FA()) {
            // no session yet: the client continues at /auth/login/verify-otp with this temp token
            return ApiResponse.<Map<String, String>>builder()
                    .result(Map.of("require2FA", "true", "tempToken", entry.tempToken()))
                    .build();
        }

        refreshTokenCookie.write(response, entry.refreshToken());

        // accessToken trả qua response body — không qua URL, không qua log.
        return ApiResponse.<Map<String, String>>builder()
                .result(Map.of("accessToken", entry.accessToken()))
                .build();
    }
    @PostMapping("/register")
    public ApiResponse<UserResponse> register(@RequestBody @Valid RegisterRequest request, HttpServletRequest http){
        rateLimiter.checkRegister(http.getRemoteAddr());
        return ApiResponse.<UserResponse>builder()
                .result(authService.register(request))
                .build();
    }

    /** Opens the link from the confirmation email (audit 28/11 S-3). */
    @PostMapping("/verify-email")
    public ApiResponse<Void> verifyEmail(@RequestBody Map<String, String> body) {
        emailVerificationService.verify(body.get("token"));
        return ApiResponse.<Void>builder().message("email verified").build();
    }

    /** Always answers 200, whether or not the email is registered; rate limited. */
    @PostMapping("/resend-verification")
    public ApiResponse<Void> resendVerification(@RequestBody Map<String, String> body, HttpServletRequest http) {
        String email = body.get("email");
        rateLimiter.checkResendVerification(http.getRemoteAddr(), email);
        emailVerificationService.resend(email);
        return ApiResponse.<Void>builder().message("if the account needs it, a new link is on its way").build();
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@RequestBody @Valid LoginRequest request,
                                           HttpServletRequest http, HttpServletResponse response){
        rateLimiter.checkLogin(http.getRemoteAddr(), request.getEmail());
        AuthResponse auth;
        try {
            auth = authService.login(request);
        } catch (AppException e) {
            // codequill_auth_logins_total{outcome="INVALID_CREDENTIALS"|…} (admin-roadmap §4.2)
            Metrics.counter("codequill.auth.logins",
                    "provider", "LOCAL", "outcome", e.getErrorCode().name()).increment();
            throw e;
        }
        Metrics.counter("codequill.auth.logins",
                "provider", "LOCAL", "outcome", auth.isRequire2FA() ? "OTP_REQUIRED" : "OK").increment();
        rateLimiter.loginSucceeded(request.getEmail());
        return ApiResponse.<AuthResponse>builder()
                .result(moveRefreshTokenToCookie(auth, response))
                .build();
    }
    @PostMapping("/login/verify-otp")
    public ApiResponse<AuthResponse> verifyLoginOtp(
            @RequestBody @Valid VerifyLoginOtpRequest req,
            HttpServletResponse response
    ) {
        return ApiResponse.<AuthResponse>builder()
                .result(moveRefreshTokenToCookie(
                        authService.verifyLoginOtp(req.getTempToken(), req.getOtpCode()), response))
                .build();
    }

    @PostMapping("/introspect")
    public ApiResponse<IntrospectResponse> introspect(@RequestBody IntrospectTokenRequest request){
        return ApiResponse.<IntrospectResponse>builder()
                .result(authService.introspect(request))
                .build();
    }

    /** Always succeeds: revokes whatever tokens are present and clears the refresh cookie. */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            HttpServletRequest request,
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
            HttpServletResponse response) {
        authService.logout(request, refreshToken);
        refreshTokenCookie.clear(response);
        return ApiResponse.<Void>builder()
                .result(null)
                .message("logout successfully")
                .build();
    }

    @PostMapping("/refresh-token")
    public ApiResponse<AuthResponse> refreshToken(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
            HttpServletResponse httpResponse
            ) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }

        return ApiResponse.<AuthResponse>builder()
                .result(moveRefreshTokenToCookie(authService.refreshToken(refreshToken), httpResponse))
                .build();
    }

    /** Puts the refresh token (if any) into the httpOnly cookie and removes it from the body. */
    private AuthResponse moveRefreshTokenToCookie(AuthResponse auth, HttpServletResponse response) {
        if (auth.getRefreshToken() != null) {
            refreshTokenCookie.write(response, auth.getRefreshToken());
            auth.setRefreshToken(null);
        }
        return auth;
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> getMe(@AuthenticationPrincipal User user){

        return ApiResponse.<UserResponse>builder()
                .result(userService.getMe(user.getEmail()))
                .build();
    }
    @PutMapping(value = "/me", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<UserResponse> updateMe(@AuthenticationPrincipal User user, @ModelAttribute @Valid UpdateProfileRequest request){

        return ApiResponse.<UserResponse>builder()
                .result(userService.updateMe(user.getEmail(), request))
                .build();
    }

    @PutMapping("/me/change-password")
    public ApiResponse<UserResponse> updatePassword(@AuthenticationPrincipal User user,@RequestBody @Valid ChangePasswordRequest request){
        return ApiResponse.<UserResponse>builder()
                .result(userService.updatePassword(user.getEmail(),request))
                .build();
    }
}

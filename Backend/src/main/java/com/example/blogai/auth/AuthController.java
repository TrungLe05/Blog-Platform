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
import com.example.blogai.user.UserService;
import com.example.blogai.user.dto.ChangePasswordRequest;
import com.example.blogai.user.dto.UpdateProfileRequest;
import com.example.blogai.user.dto.UserResponse;
import com.example.blogai.user.entity.User;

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
import java.time.Duration;
import java.util.Map;

@RestController
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    AuthService authService;

    UserService userService;

    OAuthExchangeStore oAuthExchangeStore;

    @NonFinal
    String emailClaim = "email";

    @PostMapping("/oauth2/exchange")
    public ApiResponse<Map<String, String>> exchange(@RequestBody Map<String, String> body, HttpServletResponse response) {
        String code = body.get("code");
        OAuthExchangeStore.Entry entry = oAuthExchangeStore.consume(code);

        if (entry == null) {
            throw new AppException(ErrorCode.CODE_EXPIRED);
        }

        // refreshToken vẫn đi qua cookie httpOnly như cũ — không cần frontend
        // cầm giá trị này, trình duyệt tự gửi kèm khi gọi API refresh sau này.
        ResponseCookie refreshTokenCookie = ResponseCookie.from("refreshToken", entry.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("None")
                .path("/")
                .maxAge(Duration.ofDays(7))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());

        // accessToken trả qua response body — không qua URL, không qua log.
//        return ResponseEntity.ok(Map.of("accessToken", entry.accessToken()));
        return ApiResponse.<Map<String, String>>builder()
                .result(Map.of("accessToken", entry.accessToken()))
                .build();
    }
    @PostMapping("/register")
    public ApiResponse<UserResponse> register(@RequestBody RegisterRequest request){
        return ApiResponse.<UserResponse>builder()
                .result(authService.register(request))
                .build();
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@RequestBody @Valid LoginRequest request){
        return ApiResponse.<AuthResponse>builder()
                .result(authService.login(request))
                .build();
    }
    @PostMapping("/login/verify-otp")
    public ApiResponse<AuthResponse> verifyLoginOtp(
            @RequestBody @Valid VerifyLoginOtpRequest req
    ) {
        return ApiResponse.<AuthResponse>builder()
                .result(authService.verifyLoginOtp(req.getTempToken(), req.getOtpCode()))
                .build();
    }

    @PostMapping("/introspect")
    public ApiResponse<IntrospectResponse> introspect(@RequestBody IntrospectTokenRequest request){
        return ApiResponse.<IntrospectResponse>builder()
                .result(authService.introspect(request))
                .build();
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return ApiResponse.<Void>builder()
                .result(null)
                .message("logout successfully")
                .build();
    }

    @PostMapping("/refresh-token")
    public ApiResponse<AuthResponse> refreshToken(
            @CookieValue(name = "refreshToken", required = false) String refreshTokenCookie,
            HttpServletResponse httpResponse
            ) {
        if (refreshTokenCookie == null || refreshTokenCookie.isBlank()) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }

        var response = authService.refreshToken(refreshTokenCookie);
        if(response.getRefreshToken()!=null){
            ResponseCookie refreshTokenCookieNew = ResponseCookie.from("refreshToken", response.getRefreshToken())
                    .httpOnly(true)
                    .secure(true)
                    .sameSite("None")
                    .path("/")
                    .maxAge(Duration.ofDays(7))
                    .build();
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookieNew.toString());
        }
        return ApiResponse.<AuthResponse>builder()
                .result(response)
                .build();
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

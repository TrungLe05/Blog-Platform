package com.example.blogai.security.oauth2;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.security.jwt.JwtService;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import java.io.IOException;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {
    JwtService jwtService;
    UserRepository userRepository;
    OAuthExchangeStore oAuthExchangeStore;

    @NonFinal
    @Value("${app.frontend-url}")
    String frontendUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        FilterChain chain,
                                        Authentication authentication) throws IOException {

    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();

        String email = (String) oAuth2User.getAttribute("email");

        User user = userRepository.findByEmail(email).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        // suspended accounts get no tokens through Google/GitHub either (admin-roadmap §1.1)
        if (user.isSuspendedAt(java.time.Instant.now())) {
            response.sendRedirect(frontendUrl + "/login?error=suspended");
            return;
        }

        // Không redirect JWT thật qua URL — chỉ tạo 1 mã tạm, dùng một lần, sống 30s.
        // Frontend gọi POST /api/v1/auth/oauth2/exchange để đổi mã lấy token qua body.
        // User đã bật 2FA chỉ nhận temp token và phải nhập OTP như login thường (audit H-7).
        String exchangeCode = user.isTotpVerified()
                ? oAuthExchangeStore.createFor2FA(jwtService.generateTempToken(user))
                : oAuthExchangeStore.create(jwtService.generateToken(user), jwtService.generateRefreshToken(user));

        response.sendRedirect(frontendUrl + "/oauth2/callback?code=" + exchangeCode);
    }


}
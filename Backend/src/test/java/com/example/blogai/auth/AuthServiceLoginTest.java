package com.example.blogai.auth;

import com.example.blogai.auth.dto.AuthResponse;
import com.example.blogai.auth.dto.LoginRequest;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.security.jwt.InvalidatedToken;
import com.example.blogai.security.jwt.InvalidatedTokenRepository;
import com.example.blogai.security.jwt.JwtService;
import com.example.blogai.twofactor.TotpService;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Audit M-12 (no account enumeration) and H-7 (2FA temp token: single use, 5 attempts). */
@ExtendWith(MockitoExtension.class)
class AuthServiceLoginTest {

    @Mock JwtService jwtService;
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock InvalidatedTokenRepository invalidatedTokenRepository;
    @Mock TotpService totpService;

    @InjectMocks AuthService authService;

    User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("a@test.local");
        user.setPasswordHash("hash");
        user.setTotpVerified(true);
        user.setTotpSecret("SECRET");
    }

    private static void assertCode(Throwable t, ErrorCode code) {
        assertThat(t).isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    // ── M-12 ────────────────────────────────────────────────────

    @Test
    void unknownEmailAndWrongPasswordGiveTheSameError() {
        when(userRepository.findByEmail("nobody@test.local")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("a@test.local")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@test.local", "x")))
                .satisfies(t -> assertCode(t, ErrorCode.INVALID_CREDENTIALS));
        assertThatThrownBy(() -> authService.login(new LoginRequest("a@test.local", "wrong")))
                .satisfies(t -> assertCode(t, ErrorCode.INVALID_CREDENTIALS));
    }

    @Test
    void oauthOnlyUserWithoutPasswordCannotLogInWithPassword() {
        user.setPasswordHash(null);
        when(userRepository.findByEmail("a@test.local")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("a@test.local", "anything")))
                .satisfies(t -> assertCode(t, ErrorCode.INVALID_CREDENTIALS));
        verify(passwordEncoder, never()).matches(any(), any());
    }

    // ── H-7 ─────────────────────────────────────────────────────

    private void tempTokenIsValid() {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .jwtID("temp-jti")
                .subject(user.getId().toString())
                .claim("tokenType", "TEMP_2FA")
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .build();
        when(jwtService.verifyToken("temp")).thenReturn(claims);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    void tempTokenIsBurnedAfterFiveWrongCodes() {
        tempTokenIsValid();
        when(totpService.verifyAndConsume(user, "000000")).thenReturn(false);

        for (int i = 0; i < AuthService.MAX_OTP_ATTEMPTS; i++) {
            assertThatThrownBy(() -> authService.verifyLoginOtp("temp", "000000"))
                    .satisfies(t -> assertCode(t, ErrorCode.INVALID_OTP));
        }

        // revoked exactly once, on the 5th failure
        verify(invalidatedTokenRepository, times(1)).save(any(InvalidatedToken.class));
    }

    @Test
    void tempTokenIsSingleUse() {
        tempTokenIsValid();
        when(totpService.verifyAndConsume(user, "123456")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("access");
        when(jwtService.generateRefreshToken(user)).thenReturn("refresh");

        AuthResponse response = authService.verifyLoginOtp("temp", "123456");

        assertThat(response.getToken()).isEqualTo("access");
        verify(invalidatedTokenRepository).save(any(InvalidatedToken.class));
    }

    @Test
    void accessTokenIsNotAcceptedAsTempToken() {
        JWTClaimsSet claims = new JWTClaimsSet.Builder().jwtID("j").subject(user.getId().toString())
                .claim("tokenType", "ACCESS").build();
        when(jwtService.verifyToken(anyString())).thenReturn(claims);

        assertThatThrownBy(() -> authService.verifyLoginOtp("access", "123456"))
                .satisfies(t -> assertCode(t, ErrorCode.TOKEN_INVALID));
    }
}

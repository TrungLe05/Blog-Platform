package com.example.blogai.auth;

import com.example.blogai.auth.dto.AuthResponse;
import com.example.blogai.auth.dto.IntrospectResponse;
import com.example.blogai.auth.dto.IntrospectTokenRequest;
import com.example.blogai.auth.dto.LoginRequest;
import com.example.blogai.auth.dto.RefreshTokenRequest;
import com.example.blogai.auth.dto.RegisterRequest;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.security.jwt.InvalidatedToken;
import com.example.blogai.security.jwt.InvalidatedTokenRepository;
import com.example.blogai.security.jwt.JwtService;
import com.example.blogai.twofactor.RecoveryCodeService;
import com.example.blogai.twofactor.TotpService;
import com.example.blogai.user.AccountAccess;
import com.example.blogai.user.UserMapper;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.dto.UserResponse;
import com.example.blogai.user.entity.User;

import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    JwtService jwtService;

    UserRepository userRepository;

    PasswordEncoder passwordEncoder;

    InvalidatedTokenRepository invalidatedTokenRepository;

    TotpService totpService;

    UserMapper userMapper;

    RecoveryCodeService recoveryCodeService;

    EmailVerificationService emailVerificationService;

    static final int MAX_OTP_ATTEMPTS = 5;

    /** Wrong-OTP count per temp token (jti); entries go away on success or lockout. */
    java.util.Map<String, Integer> otpAttempts = new java.util.concurrent.ConcurrentHashMap<>();
    /** Creates an unverified account and emails the confirmation link (audit 28/11 S-3). */
    @org.springframework.transaction.annotation.Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_EXISTED);
        }
        User user = userMapper.toUser(request);
        user.setPasswordHash(passwordEncoder.encode(request.getPasswordHash()));
        user.setEmailVerified(false);
        User saved = userRepository.save(user);
        emailVerificationService.sendVerification(saved);
        return userMapper.toResponse(saved);
    }

    // Login step 1: Verify email and password
    public AuthResponse login(LoginRequest request){
        // Same error for unknown email and wrong password, so login can't be used to probe
        // which emails are registered (audit M-12). OAuth-only users have no password hash.
        var user = userRepository.findByEmail(request.getEmail())
                .filter(u -> u.getPasswordHash() != null
                        && passwordEncoder.matches(request.getPassword(), u.getPasswordHash()))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));

        // Only after the password matched, so this does not reveal which emails exist (S-3)
        if (!user.isEmailVerified()) {
            throw new AppException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        AccountAccess.requireCanSignIn(user);

        if(user.isTotpVerified()){
            return AuthResponse.builder()
                    .require2FA(true)
                    .tempToken(jwtService.generateTempToken(user))
                    .build();
        }

        return AuthResponse.builder()
                .token(jwtService.generateToken(user))
                .refreshToken(jwtService.generateRefreshToken(user))
                .build();
    }

    // Login step 2: verify OTP
    public AuthResponse verifyLoginOtp(String tempToken, String otpCode) {
        JWTClaimsSet jwtClaimsSet;
        String tokenType;
        try{
            jwtClaimsSet = jwtService.verifyToken(tempToken);
            tokenType = jwtClaimsSet.getStringClaim("tokenType");
        }catch(AppException | java.text.ParseException e){
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
        // verify type token must be tempToken(TEMP_2FA)
        if(!"TEMP_2FA".equals(tokenType) || otpCode == null){
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        UUID userId = UUID.fromString(jwtClaimsSet.getSubject());
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));


        AccountAccess.requireCanSignIn(user);

        boolean verified;

        // Recovery code có dạng XXXX-XXXX-XXXX, không phải 6 chữ số
        if (otpCode.contains("-") || otpCode.length() > 6) {
            verified = recoveryCodeService.verifyAndConsume(user, otpCode);
        } else {
            // OTP thông thường
            verified = totpService.verifyAndConsume(user, otpCode);
        }

        String jti = jwtClaimsSet.getJWTID();
        if (!verified) {
            // At most MAX_OTP_ATTEMPTS wrong codes per temp token, then the token is burned
            // and the user has to log in with the password again (audit H-7: brute force).
            if (otpAttempts.merge(jti, 1, Integer::sum) >= MAX_OTP_ATTEMPTS) {
                otpAttempts.remove(jti);
                revokeQuietly(tempToken);
            }
            throw new AppException(ErrorCode.INVALID_OTP);
        }

        // Single use: the temp token can't be exchanged for a second session
        otpAttempts.remove(jti);
        revokeQuietly(tempToken);

        return AuthResponse.builder()
                .token(jwtService.generateToken(user))
                .refreshToken(jwtService.generateRefreshToken(user))
                .build();
    }


    /**
     * Revokes the access token from the Authorization header and the refresh token from the
     * cookie, whichever are present and still valid. Never fails, so the client can always
     * finish logging out (e.g. when the access token has already expired).
     */
    public void logout(HttpServletRequest request, String refreshToken){
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            revokeQuietly(authHeader.substring(7));
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            revokeQuietly(refreshToken);
        }
    }

    private void revokeQuietly(String token) {
        try {
            JWTClaimsSet claims = jwtService.verifyToken(token);
            invalidatedTokenRepository.save(
                    InvalidatedToken.builder()
                            .id(claims.getJWTID())
                            .expiryTime(claims.getExpirationTime().toInstant())
                            .build()
            );
        } catch (AppException e) {
            // already expired, revoked or malformed: nothing left to revoke
            log.debug("Skip revoking token on logout: {}", e.getErrorCode());
        }
    }

    public AuthResponse refreshToken(String refreshToken){
        JWTClaimsSet jwtClaimsSet = jwtService.verifyToken(refreshToken);

        if(!"refresh".equalsIgnoreCase(jwtClaimsSet.getClaim("tokenType").toString())){
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        invalidatedTokenRepository.save(
          InvalidatedToken.builder()
                  .id(jwtClaimsSet.getJWTID())
                  .expiryTime(jwtClaimsSet.getExpirationTime().toInstant())
                  .build()
        );

        var user = userRepository.findById(
                UUID.fromString(jwtClaimsSet.getSubject()))
                .orElseThrow(
                ()-> new AppException(ErrorCode.USER_NOT_EXISTED)
                );
        // a suspension also stops refreshing, and a refresh token from before the cut-off is dead
        AccountAccess.requireCanSignIn(user);
        if (!user.acceptsTokenIssuedAt(jwtClaimsSet.getIssueTime())) {
            throw new AppException(ErrorCode.REFRESH_TOKEN_INVALID);
        }

        return AuthResponse.builder()
                .token(jwtService.generateToken(user))
                .refreshToken(jwtService.generateRefreshToken(user))
                .build();
    }

    public IntrospectResponse introspect (IntrospectTokenRequest request){
        try {
            JWTClaimsSet claimsSet = jwtService.verifyToken(request.getToken());

            return IntrospectResponse.builder()
                    .email(claimsSet.getClaim("email").toString())
                    .valid(true)
                    .role(claimsSet.getClaim("role").toString())
                    .build();
        } catch (Exception e) {
            return IntrospectResponse.builder().valid(false).build();
        }

    }



}

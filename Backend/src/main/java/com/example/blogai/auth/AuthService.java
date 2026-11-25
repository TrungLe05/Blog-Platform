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
    public UserResponse register(RegisterRequest request) {
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_EXISTED);
        }
        User user = userMapper.toUser(request);
        user.setPasswordHash(passwordEncoder.encode(request.getPasswordHash()));
        return userMapper.toResponse(userRepository.save(user));
    }

    // Login step 1: Verify email and password
    public AuthResponse login(LoginRequest request){
        var user = userRepository.findByEmail(
                request.getEmail()).orElseThrow(
                () -> new AppException(ErrorCode.USER_NOT_EXISTED)
        );

        if(!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())){
            throw new AppException(ErrorCode.PASSWORD_INCORRECT);
        }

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
        // verify token
        try{
            jwtClaimsSet = jwtService.verifyToken(tempToken);

        }catch(AppException e){
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }
        // verify type token must be tempToken(TEMP_2FA)
        String tokenType = jwtService.extractTokenType(tempToken);
        if(!"TEMP_2FA".equals(tokenType)){
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        UUID userId = UUID.fromString(jwtClaimsSet.getSubject());
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));


        boolean verified;

        // Recovery code có dạng XXXX-XXXX-XXXX, không phải 6 chữ số
        if (otpCode.contains("-") || otpCode.length() > 6) {
            verified = recoveryCodeService.verifyAndConsume(user, otpCode);
        } else {
            // OTP thông thường
            verified = totpService.verifyCode(user.getTotpSecret(), otpCode);
        }

        if (!verified) throw new AppException(ErrorCode.INVALID_OTP);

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

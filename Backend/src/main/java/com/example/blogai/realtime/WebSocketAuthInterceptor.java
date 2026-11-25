package com.example.blogai.realtime;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.security.jwt.JwtService;
import com.example.blogai.user.UserRepository;

import com.nimbusds.jwt.JWTClaimsSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null) return message;

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            log.info("=== WS CONNECT RECEIVED ===");

            String token = accessor.getFirstNativeHeader("Authorization");
            log.info("=== TOKEN HEADER: {} ===", token != null ? token.substring(0, 20) + "..." : "NULL");

            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
                try {
                    JWTClaimsSet claims = jwtService.verifyToken(token);
                    log.info("=== TOKEN VERIFIED, subject: {} ===", claims.getSubject());

                    String tokenType = claims.getStringClaim("tokenType");
                    log.info("=== TOKEN TYPE: {} ===", tokenType);

                    if (!"ACCESS".equals(tokenType)) {
                        log.warn("=== REJECTED: not ACCESS token ===");
                        throw new AppException(null);
                    }

                    UUID userId = UUID.fromString(claims.getSubject());
                    var userOpt = userRepository.findById(userId);
                    log.info("=== USER FOUND: {} ===", userOpt.isPresent());

                    userOpt.ifPresent(user -> {
                        UsernamePasswordAuthenticationToken auth =
                                new UsernamePasswordAuthenticationToken(
                                        user, null,
                                        List.of(new SimpleGrantedAuthority(
                                                "ROLE_" + user.getRole().name()))
                                );
                        accessor.setUser(auth);
                        log.info("=== PRINCIPAL SET: {} ===", auth.getName());
                    });

                } catch (Exception e) {
                    log.warn("=== WS AUTH FAILED: {} ===", e.getMessage());
                }
            } else {
                log.warn("=== NO BEARER TOKEN IN CONNECT FRAME ===");
            }
        }

        return message;
    }
}
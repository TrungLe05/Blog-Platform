package com.example.blogai.realtime;

import com.example.blogai.security.jwt.JwtService;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;

import com.nimbusds.jwt.JWTClaimsSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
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
            // Reject the CONNECT outright when the token is missing or invalid; before, the
            // connection was accepted anonymously and later frames failed with NPEs.
            accessor.setUser(authenticate(accessor.getFirstNativeHeader("Authorization")));
        }

        return message;
    }

    private UsernamePasswordAuthenticationToken authenticate(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessageDeliveryException("Missing bearer token");
        }
        try {
            JWTClaimsSet claims = jwtService.verifyToken(header.substring(7));
            if (!"ACCESS".equals(claims.getStringClaim("tokenType"))) {
                throw new MessageDeliveryException("Not an access token");
            }
            User user = userRepository.findById(UUID.fromString(claims.getSubject()))
                    .orElseThrow(() -> new MessageDeliveryException("Unknown user"));
            if (!com.example.blogai.user.AccountAccess.allowsToken(user, claims)) {
                throw new MessageDeliveryException("Account suspended or session ended");
            }
            return new UsernamePasswordAuthenticationToken(
                    user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        } catch (MessageDeliveryException e) {
            throw e;
        } catch (Exception e) {
            log.debug("WS auth failed: {}", e.getMessage());
            throw new MessageDeliveryException("Invalid token");
        }
    }
}

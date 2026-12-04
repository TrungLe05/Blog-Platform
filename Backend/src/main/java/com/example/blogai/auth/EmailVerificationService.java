package com.example.blogai.auth;

import com.example.blogai.auth.entity.EmailVerificationToken;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.mail.MailSender;
import com.example.blogai.mail.MailTemplates;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.AuthProvider;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Email ownership for local sign-ups (audit 28/11 S-3): register sends a link to
 * {@code {FRONTEND_URL}/verify-email?token=…}; the token is random, stored as SHA-256, single use,
 * valid for 24 hours. Login refuses unverified accounts with EMAIL_NOT_VERIFIED (403).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EmailVerificationService {

    static final Duration TOKEN_TTL = Duration.ofHours(24);
    private static final String SUBJECT = "Confirm your email for Codequill";
    private static final SecureRandom RANDOM = new SecureRandom();

    EmailVerificationTokenRepository tokenRepository;
    UserRepository userRepository;
    MailSender mailSender;
    MailTemplates mailTemplates;

    @NonFinal
    @Value("${app.frontend-url}")
    String frontendUrl;

    /** Creates a fresh link (older ones stop working) and emails it once the transaction commits. */
    @Transactional
    public void sendVerification(User user) {
        tokenRepository.deleteAllByUserId(user.getId());
        String token = newToken();
        tokenRepository.save(EmailVerificationToken.builder()
                .user(user)
                .tokenHash(hash(token))
                .expiresAt(Instant.now().plus(TOKEN_TTL))
                .build());

        String link = frontendUrl.replaceAll("/+$", "") + "/verify-email?token=" + token;
        String to = user.getEmail();
        String name = user.getFullName();
        Runnable send = () -> {
            try {
                mailSender.send(to, SUBJECT, textBody(name, link), htmlBody(name, link));
            } catch (Exception e) {
                // the account exists either way; the user can ask for a new link
                log.error("Could not send the verification email to user {}: {}", user.getId(), e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { send.run(); }
            });
        } else {
            send.run();
        }
    }

    /**
     * "Send the link again". Says nothing about whether the email is registered: unknown,
     * OAuth and already verified addresses are silently skipped.
     */
    @Transactional
    public void resend(String email) {
        if (email == null || email.isBlank()) return;
        userRepository.findByEmail(email.trim())
                .filter(u -> u.getProvider() == AuthProvider.LOCAL && !u.isEmailVerified())
                .ifPresent(this::sendVerification);
    }

    @Transactional
    public void verify(String token) {
        if (token == null || token.isBlank()) throw new AppException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        EmailVerificationToken row = tokenRepository.findByTokenHash(hash(token.trim()))
                .orElseThrow(() -> new AppException(ErrorCode.VERIFICATION_TOKEN_INVALID));
        if (row.getUsedAt() != null || row.getExpiresAt().isBefore(Instant.now())) {
            throw new AppException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        }
        row.setUsedAt(Instant.now());
        User user = row.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        tokenRepository.save(row);
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String textBody(String name, String link) {
        return "Hi " + name + ",\n\n"
                + "Confirm your email to finish creating your Codequill account:\n" + link + "\n\n"
                + "The link works once and expires in 24 hours. If you did not sign up, ignore this email.\n";
    }

    private String htmlBody(String name, String link) {
        String p = "<p style=\"margin:0 0 16px 0;\">";
        return mailTemplates.render(
                SUBJECT,
                "One click to finish creating your Codequill account.",
                "Confirm your email",
                p + "Hi " + MailTemplates.escape(name) + ",</p>"
                        + p + "Welcome to Codequill! Confirm your email address to finish creating your account"
                        + " and start writing, publishing and following other writers.</p>",
                "Confirm my email",
                link,
                "The link works once and expires in 24 hours. If you did not create a Codequill account,"
                        + " you can safely ignore this email.");
    }
}

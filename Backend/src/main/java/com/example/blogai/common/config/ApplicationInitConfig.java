package com.example.blogai.common.config;

import com.example.blogai.admin.AdminAuditService;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.AccountStatus;
import com.example.blogai.user.entity.AuthProvider;
import com.example.blogai.user.entity.User;
import com.example.blogai.user.entity.UserRole;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Locale;
import java.util.Map;

/**
 * Creates the first ADMIN account at startup (docs/admin-roadmap.md §1.2), from
 * {@code ADMIN_EMAIL} / {@code ADMIN_PASSWORD} / {@code ADMIN_FULL_NAME}. Nothing happens when the
 * email or password is empty, so a missing configuration never creates an account.
 *
 * <ul>
 *   <li>The account skips sign-up checks: no confirmation email (email_verified = true), no rate limit,
 *       status ACTIVE, local login with the given password.</li>
 *   <li>Runs on every start but only acts once: an existing account is never given a new password.</li>
 *   <li>An existing account with that email is promoted to ADMIN only if its email is verified;
 *       otherwise whoever registered the address first (maybe not its owner) would become admin.</li>
 *   <li>The admin area still asks for two-factor authentication (AdminAccessInterceptor):
 *       sign in once, turn 2FA on in Settings, then /admin opens.</li>
 * </ul>
 * Remove ADMIN_PASSWORD from the server's .env once the account exists.
 */
@Slf4j
@Configuration
public class ApplicationInitConfig {

    static final int MIN_PASSWORD_LENGTH = 12;

    @Bean
    ApplicationRunner applicationRunner(UserRepository userRepository,
                                        PasswordEncoder passwordEncoder,
                                        AdminAuditService audit,
                                        TransactionTemplate transactionTemplate,
                                        @Value("${app.init.admin.email:}") String rawEmail,
                                        @Value("${app.init.admin.password:}") String password,
                                        @Value("${app.init.admin.full-name:Administrator}") String fullName) {
        return args -> {
            String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
            if (email.isEmpty() || password == null || password.isBlank()) {
                log.info("No initial admin configured (ADMIN_EMAIL / ADMIN_PASSWORD empty); skipping");
                return;
            }
            if (password.length() < MIN_PASSWORD_LENGTH) {
                log.error("ADMIN_PASSWORD must be at least {} characters; the initial admin was not created", MIN_PASSWORD_LENGTH);
                return;
            }

            transactionTemplate.executeWithoutResult(tx -> {
                User existing = userRepository.findByEmail(email).orElse(null);

                if (existing == null) {
                    User admin = new User();
                    admin.setEmail(email);
                    admin.setFullName(fullName == null || fullName.isBlank() ? "Administrator" : fullName.trim());
                    admin.setPasswordHash(passwordEncoder.encode(password));
                    admin.setProvider(AuthProvider.LOCAL);
                    admin.setRole(UserRole.ADMIN);
                    admin.setEmailVerified(true);
                    admin.setStatus(AccountStatus.ACTIVE);
                    User saved = userRepository.save(admin);
                    audit.record(saved, "ADMIN_BOOTSTRAP", "USER", saved.getId(), Map.of("created", true));
                    log.warn("Created the initial ADMIN account {}. Sign in, turn on two-factor authentication, "
                            + "then remove ADMIN_PASSWORD from the environment.", email);
                    return;
                }

                if (existing.getRole() == UserRole.ADMIN) {
                    log.info("Initial admin {} already exists; ADMIN_PASSWORD is ignored and can be removed", email);
                    return;
                }

                if (!existing.isEmailVerified()) {
                    log.error("An unverified account already uses {}; it was NOT made admin. "
                            + "Confirm that email or pick another ADMIN_EMAIL.", email);
                    return;
                }

                existing.setRole(UserRole.ADMIN);
                userRepository.save(existing);
                audit.record(existing, "ADMIN_BOOTSTRAP", "USER", existing.getId(), Map.of("promoted", true));
                log.warn("Promoted the existing account {} to ADMIN (its password was not changed)", email);
            });
        };
    }
}

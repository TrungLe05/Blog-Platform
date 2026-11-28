package com.example.blogai.user.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Data
@Entity
@Table(name = "users", schema = "public", indexes = {
        @Index(name = "idx_users_email",
                columnList = "email"),
        @Index(name = "idx_users_provider",
                columnList = "provider, provider_id")}, uniqueConstraints = {@UniqueConstraint(name = "users_email_key",
        columnNames = {"email"})})
public class User implements UserDetails {
    @Id
    @ColumnDefault("gen_random_uuid()")
    @Column(name = "id", nullable = false)
    @GeneratedValue(strategy = GenerationType.UUID)

    private UUID id;

    @Size(max = 255)
    @NotNull
    @Column(name = "email", nullable = false)
    private String email;

    @Size(max = 255)
    @Column(name = "password_hash")
    private String passwordHash;

    @Size(max = 100)
    @NotNull
    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "avatar_url", length = Integer.MAX_VALUE)
    private String avatarUrl;


    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "provider", nullable = false)
    private AuthProvider provider = AuthProvider.LOCAL;

    @Size(max = 255)
    @Column(name = "provider_id")
    private String providerId;

    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "role", nullable = false)
    private UserRole role = UserRole.USER;

    @ColumnDefault("now()")
    @Column(name = "created_at", nullable = false)  // nullable = false giữ constraint ở DB
    @CreationTimestamp
    private Instant createdAt;

    @ColumnDefault("now()")
    @Column(name = "updated_at", nullable = false)
    @UpdateTimestamp
    private Instant updatedAt;

    @ColumnDefault("false")
    @Column(name = "avatar_customized", nullable = false)
    private boolean avatarCustomized = false;

    @Column(name = "totp_secret", length = 64)
    private String totpSecret;

    @ColumnDefault("false")
    @Column(name = "totp_verified", nullable = false)
    private boolean totpVerified = false;

    /** Local sign-ups start unverified and cannot log in until they open the emailed link (audit 28/11 S-3). */
    @ColumnDefault("false")
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    /** docs/admin-roadmap.md §1.1: ACTIVE, WARNED or SUSPENDED. */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private AccountStatus status = AccountStatus.ACTIVE;

    /** Why the admin warned or suspended the account; shown to the user. */
    @Column(name = "status_reason", length = Integer.MAX_VALUE)
    private String statusReason;

    /** End of a suspension; null = until an admin lifts it. */
    @Column(name = "suspended_until")
    private Instant suspendedUntil;

    /** JWTs issued at or before this second are refused (a suspension ends live sessions). */
    @Column(name = "tokens_valid_after")
    private Instant tokensValidAfter;

    /** Suspended right now (a suspension with an end date in the past no longer counts). */
    public boolean isSuspendedAt(Instant now) {
        return status == AccountStatus.SUSPENDED && (suspendedUntil == null || suspendedUntil.isAfter(now));
    }

    /** False for a token issued before {@link #tokensValidAfter} (compared in whole seconds, like JWT iat). */
    public boolean acceptsTokenIssuedAt(java.util.Date issuedAt) {
        if (tokensValidAfter == null) return true;
        return issuedAt != null && issuedAt.toInstant().getEpochSecond() > tokensValidAfter.getEpochSecond();
    }

    /** Last TOTP time step accepted; a code from this step or earlier is rejected (no replay). */
    @Column(name = "totp_last_used_step")
    private Long totpLastUsedStep;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public @Nullable String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return id.toString();
    }

    @Override
    public boolean isAccountNonExpired() {
        return UserDetails.super.isAccountNonExpired();
    }

    @Override
    public boolean isAccountNonLocked() {
        return UserDetails.super.isAccountNonLocked();
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return UserDetails.super.isCredentialsNonExpired();
    }

    @Override
    public boolean isEnabled() {
        return UserDetails.super.isEnabled();
    }
}
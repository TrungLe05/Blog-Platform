package com.example.blogai.admin;

import com.example.blogai.admin.dto.AccountActionRequest;
import com.example.blogai.admin.dto.AdminUserResponse;
import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.common.response.PagedResponse;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.AccountStatus;
import com.example.blogai.user.entity.User;
import com.example.blogai.user.entity.UserRole;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Account actions for admins (docs/admin-roadmap.md §1.1, §1.4). Admins cannot act on themselves
 * or on another admin, so no single account can lock the others out.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminUserService {

    UserRepository userRepository;
    BlogRepository blogRepository;
    AdminAuditService audit;
    AdminNotifier notifier;

    @Transactional(readOnly = true)
    public PagedResponse<AdminUserResponse> search(String query, AccountStatus status, int page, int size) {
        String q = query == null ? "" : query.trim().toLowerCase();
        var statuses = status == null ? EnumSet.allOf(AccountStatus.class) : EnumSet.of(status);
        var result = userRepository.searchForAdmin(q, statuses,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return PagedResponse.of(result.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public AdminUserResponse get(UUID userId) {
        return toResponse(find(userId));
    }

    @Transactional
    public AdminUserResponse warn(User admin, UUID userId, AccountActionRequest request) {
        User user = findTarget(admin, userId);
        Map<String, Object> before = snapshot(user);
        if (!user.isSuspendedAt(Instant.now())) user.setStatus(AccountStatus.WARNED);
        user.setStatusReason(request.getReason().trim());
        userRepository.save(user);
        audit.record(admin, "USER_WARN", "USER", userId, change(before, user));
        notifier.notifyAfterCommit(user.getId(), "ACCOUNT_WARNED", user.getStatusReason(), null);
        return toResponse(user);
    }

    @Transactional
    public AdminUserResponse suspend(User admin, UUID userId, AccountActionRequest request) {
        User user = findTarget(admin, userId);
        Map<String, Object> before = snapshot(user);
        Instant now = Instant.now();
        user.setStatus(AccountStatus.SUSPENDED);
        user.setStatusReason(request.getReason().trim());
        user.setSuspendedUntil(request.getDays() == null ? null : now.plus(Duration.ofDays(request.getDays())));
        // every token issued so far stops working, the open session included (REST filter, refresh, STOMP)
        user.setTokensValidAfter(now.truncatedTo(ChronoUnit.SECONDS));
        userRepository.save(user);
        audit.record(admin, "USER_SUSPEND", "USER", userId, change(before, user));
        notifier.notifyAfterCommit(user.getId(), "ACCOUNT_SUSPENDED", user.getStatusReason(), null);
        return toResponse(user);
    }

    @Transactional
    public AdminUserResponse reactivate(User admin, UUID userId, AccountActionRequest request) {
        User user = findTarget(admin, userId);
        Map<String, Object> before = snapshot(user);
        user.setStatus(AccountStatus.ACTIVE);
        user.setStatusReason(null);
        user.setSuspendedUntil(null);
        userRepository.save(user);
        Map<String, Object> details = change(before, user);
        details.put("reason", request.getReason().trim());
        audit.record(admin, "USER_REACTIVATE", "USER", userId, details);
        return toResponse(user);
    }

    // ── helpers ─────────────────────────────────────────────────

    private User find(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
    }

    private User findTarget(User admin, UUID userId) {
        User user = find(userId);
        if (user.getId().equals(admin.getId()) || user.getRole() == UserRole.ADMIN) {
            throw new AppException(ErrorCode.ADMIN_TARGET_FORBIDDEN);
        }
        return user;
    }

    private static Map<String, Object> snapshot(User user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", user.getStatus().name());
        m.put("statusReason", user.getStatusReason());
        m.put("suspendedUntil", user.getSuspendedUntil() == null ? null : user.getSuspendedUntil().toString());
        return m;
    }

    private static Map<String, Object> change(Map<String, Object> before, User after) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("before", before);
        m.put("after", snapshot(after));
        return m;
    }

    /** The status a person would see now: a suspension whose end date passed counts as ACTIVE. */
    static String effectiveStatus(User u) {
        if (u.getStatus() == AccountStatus.SUSPENDED && !u.isSuspendedAt(Instant.now())) return AccountStatus.ACTIVE.name();
        return u.getStatus().name();
    }

    AdminUserResponse toResponse(User u) {
        return AdminUserResponse.builder()
                .id(u.getId().toString())
                .email(u.getEmail())
                .fullName(u.getFullName())
                .avatarUrl(u.getAvatarUrl())
                .role(u.getRole().name())
                .provider(u.getProvider().name())
                .status(effectiveStatus(u))
                .statusReason(u.getStatusReason())
                .suspendedUntil(u.getSuspendedUntil())
                .emailVerified(u.isEmailVerified())
                .twoFactorEnabled(u.isTotpVerified())
                .createdAt(u.getCreatedAt())
                .publishedCount(blogRepository.countByAuthorIdAndStatus(u.getId(), BlogStatus.PUBLISHED))
                .hiddenCount(blogRepository.countByAuthorIdAndModerationState(u.getId(), ModerationState.HIDDEN))
                .build();
    }
}

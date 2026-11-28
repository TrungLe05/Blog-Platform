package com.example.blogai.admin;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.user.entity.User;
import com.example.blogai.user.entity.UserRole;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Third gate for {@code /admin/**}, after SecurityConfig and the class-level @PreAuthorize:
 * an admin without two-factor authentication gets ADMIN_2FA_REQUIRED (docs/admin-roadmap.md §1.2).
 */
@Component
public class AdminAccessInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof User user) || user.getRole() != UserRole.ADMIN) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if (!user.isTotpVerified()) {
            throw new AppException(ErrorCode.ADMIN_2FA_REQUIRED);
        }
        return true;
    }
}

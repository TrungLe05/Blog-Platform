package com.example.blogai.admin;

import com.example.blogai.admin.dto.AccountActionRequest;
import com.example.blogai.admin.dto.AdminUserResponse;
import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.common.response.PagedResponse;
import com.example.blogai.user.entity.AccountStatus;
import com.example.blogai.user.entity.User;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** User management (docs/admin-roadmap.md §1.4). */
@RestController
@RequestMapping("/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminUserController {

    AdminUserService service;

    @GetMapping
    public ApiResponse<PagedResponse<AdminUserResponse>> search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.<PagedResponse<AdminUserResponse>>builder()
                .result(service.search(q, status, page, size)).build();
    }

    @GetMapping("/{userId}")
    public ApiResponse<AdminUserResponse> get(@PathVariable UUID userId) {
        return ApiResponse.<AdminUserResponse>builder().result(service.get(userId)).build();
    }

    @PostMapping("/{userId}/warn")
    public ApiResponse<AdminUserResponse> warn(@AuthenticationPrincipal User admin, @PathVariable UUID userId,
                                               @RequestBody @Valid AccountActionRequest request) {
        return ApiResponse.<AdminUserResponse>builder().result(service.warn(admin, userId, request)).build();
    }

    @PostMapping("/{userId}/suspend")
    public ApiResponse<AdminUserResponse> suspend(@AuthenticationPrincipal User admin, @PathVariable UUID userId,
                                                  @RequestBody @Valid AccountActionRequest request) {
        return ApiResponse.<AdminUserResponse>builder().result(service.suspend(admin, userId, request)).build();
    }

    @PostMapping("/{userId}/reactivate")
    public ApiResponse<AdminUserResponse> reactivate(@AuthenticationPrincipal User admin, @PathVariable UUID userId,
                                                     @RequestBody @Valid AccountActionRequest request) {
        return ApiResponse.<AdminUserResponse>builder().result(service.reactivate(admin, userId, request)).build();
    }
}

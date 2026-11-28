package com.example.blogai.user;

import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.common.response.PagedResponse;
import com.example.blogai.user.dto.PublicUserResponse;
import com.example.blogai.user.dto.UserResponse;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/users")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController {
    UserService userService;

    // Registration lives in POST /auth/register (the old duplicate /users/register is gone).

    @GetMapping("/{userId}")
    public ApiResponse<PublicUserResponse> getUser(@PathVariable UUID userId, @AuthenticationPrincipal User currentUser) {
        // principal is our User entity (set by JwtAuthFilter), not a Spring Jwt — that was always null (audit H-8)
        return ApiResponse.<PublicUserResponse>builder()
                .result(userService.getUser(userId, currentUser.getId()))
                .build();
    }


    /** Full user list with emails: admin only (audit M-11). */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ApiResponse<List<UserResponse>> getAllUser(){
        return ApiResponse.<List<UserResponse>>builder()
                .result(userService.getAllUser())
                .build();
    }

    /**
     * Tìm kiếm user theo keyword, có phân trang.
     * Frontend gọi sau khi user ngừng gõ (debounce 300ms).
     *
     * GET /users/search?keyword=john&page=0&size=10
     */
    @GetMapping("/search")
    public ApiResponse<PagedResponse<PublicUserResponse>> searchUsers(
            @AuthenticationPrincipal User user,
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.<PagedResponse<PublicUserResponse>>builder()
                .result(userService.searchUsers(keyword, page, size, user.getId()))
                .build();
    }

}

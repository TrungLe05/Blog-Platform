package com.example.blogai.Controller;

import com.example.blogai.Service.UserService;
import com.example.blogai.dtos.request.RegisterRequest;
import com.example.blogai.dtos.response.ApiResponse;
import com.example.blogai.dtos.response.PagedResponse;
import com.example.blogai.dtos.response.UserResponse;
import com.example.blogai.entities.User;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/users")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController {
    UserService userService;

    @PostMapping("/register")
    public ApiResponse<UserResponse> createUser (@RequestBody @Valid RegisterRequest request) {
        return ApiResponse.<UserResponse>builder()
                .result(userService.createUser(request))
                .build();

    }

    @GetMapping("/{userId}")
    public ApiResponse<UserResponse> getUser(@PathVariable UUID userId, @AuthenticationPrincipal Jwt jwt) throws Exception {
        return ApiResponse.<UserResponse>builder()
                .result(userService.getUser(userId, UUID.fromString(jwt.getSubject())))
                .build();
    }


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
    public ApiResponse<PagedResponse<UserResponse>> searchUsers(
            @AuthenticationPrincipal User user,
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.<PagedResponse<UserResponse>>builder()
                .result(userService.searchUsers(keyword, page, size, user.getId()))
                .build();
    }

}

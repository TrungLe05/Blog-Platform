package com.example.blogai.moderation;

import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.moderation.dto.ReportRequest;
import com.example.blogai.security.ratelimit.AuthRateLimiter;
import com.example.blogai.user.entity.User;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** "Report this story" for readers and "Appeal" for authors of a hidden story (admin-roadmap §3.5). */
@RestController
@RequestMapping("/blogs/{blogId}")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ReportController {

    ReportService reportService;
    AuthRateLimiter rateLimiter;

    @PostMapping("/report")
    public ApiResponse<Void> report(@AuthenticationPrincipal User user, @PathVariable UUID blogId,
                                    @RequestBody @Valid ReportRequest request) {
        rateLimiter.checkReport(user.getId().toString());
        reportService.report(user, blogId, request);
        return ApiResponse.<Void>builder().message("thanks, an admin will look at it").build();
    }

    @PostMapping("/appeal")
    public ApiResponse<Void> appeal(@AuthenticationPrincipal User user, @PathVariable UUID blogId,
                                    @RequestBody @Valid ReportRequest request) {
        rateLimiter.checkReport(user.getId().toString());
        reportService.appeal(user, blogId, request);
        return ApiResponse.<Void>builder().message("appeal sent").build();
    }
}

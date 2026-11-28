package com.example.blogai.admin;

import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.common.response.PagedResponse;
import com.example.blogai.moderation.AdminModerationService;
import com.example.blogai.moderation.dto.BlogReviewResponse;
import com.example.blogai.moderation.dto.DecisionRequest;
import com.example.blogai.moderation.dto.ReportResponse;
import com.example.blogai.moderation.entity.ModerationReport;
import com.example.blogai.user.entity.User;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Moderation queue and decisions (docs/admin-roadmap.md §3.4, §4.1). */
@RestController
@RequestMapping("/admin/moderation")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminModerationController {

    AdminModerationService service;

    @GetMapping("/reports")
    public ApiResponse<PagedResponse<ReportResponse>> queue(
            @RequestParam(defaultValue = "OPEN") ModerationReport.Status status,
            @RequestParam(required = false) ModerationReport.Source source,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.<PagedResponse<ReportResponse>>builder()
                .result(service.queue(status, source, page, size)).build();
    }

    @GetMapping("/blogs/{blogId}")
    public ApiResponse<BlogReviewResponse> review(@PathVariable UUID blogId) {
        return ApiResponse.<BlogReviewResponse>builder().result(service.review(blogId)).build();
    }

    @PostMapping("/blogs/{blogId}/decision")
    public ApiResponse<BlogReviewResponse> decide(@AuthenticationPrincipal User admin, @PathVariable UUID blogId,
                                                  @RequestBody @Valid DecisionRequest request) {
        return ApiResponse.<BlogReviewResponse>builder().result(service.decide(admin, blogId, request)).build();
    }
}

package com.example.blogai.admin;

import com.example.blogai.admin.dto.AdminStatsResponse;
import com.example.blogai.admin.entity.AdminAuditLog;
import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.common.response.PagedResponse;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Admin overview numbers and the audit log (docs/admin-roadmap.md §1.3, §4.1). */
@RestController
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminOverviewController {

    AdminStatsService statsService;
    AdminAuditLogRepository auditLogRepository;

    @GetMapping("/stats")
    public ApiResponse<AdminStatsResponse> stats() {
        return ApiResponse.<AdminStatsResponse>builder().result(statsService.stats()).build();
    }

    /** Read only: there is no endpoint that edits or deletes the log. */
    @GetMapping("/audit-log")
    public ApiResponse<PagedResponse<AdminAuditLog>> auditLog(@RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "30") int size) {
        var result = auditLogRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return ApiResponse.<PagedResponse<AdminAuditLog>>builder().result(PagedResponse.of(result)).build();
    }
}

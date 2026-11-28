package com.example.blogai.admin;

import com.example.blogai.ai.AIService;
import com.example.blogai.ai.AiPromptKey;
import com.example.blogai.ai.AiPromptService;
import com.example.blogai.ai.dto.AiPromptHistoryResponse;
import com.example.blogai.ai.dto.AiPromptPreviewRequest;
import com.example.blogai.ai.dto.AiPromptResponse;
import com.example.blogai.ai.dto.AiPromptUpdateRequest;
import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.security.ratelimit.AuthRateLimiter;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Editable AI prompts (docs/admin-roadmap.md §2.5). */
@RestController
@RequestMapping("/admin/ai-prompts")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminPromptController {

    AiPromptService promptService;
    AIService aiService;
    AuthRateLimiter rateLimiter;

    @GetMapping
    public ApiResponse<List<AiPromptResponse>> list() {
        return ApiResponse.<List<AiPromptResponse>>builder().result(promptService.list()).build();
    }

    @GetMapping("/{key}")
    public ApiResponse<AiPromptResponse> get(@PathVariable String key) {
        return ApiResponse.<AiPromptResponse>builder().result(promptService.get(key)).build();
    }

    @PutMapping("/{key}")
    public ApiResponse<AiPromptResponse> update(@AuthenticationPrincipal User admin, @PathVariable String key,
                                                @RequestBody AiPromptUpdateRequest request) {
        return ApiResponse.<AiPromptResponse>builder()
                .result(promptService.update(admin, key, request.getContent(), request.getVersion())).build();
    }

    @PostMapping("/{key}/reset")
    public ApiResponse<AiPromptResponse> reset(@AuthenticationPrincipal User admin, @PathVariable String key) {
        return ApiResponse.<AiPromptResponse>builder().result(promptService.reset(admin, key)).build();
    }

    @GetMapping("/{key}/history")
    public ApiResponse<List<AiPromptHistoryResponse>> history(@PathVariable String key) {
        return ApiResponse.<List<AiPromptHistoryResponse>>builder().result(promptService.history(key)).build();
    }

    @PostMapping("/{key}/history/{historyId}/restore")
    public ApiResponse<AiPromptResponse> restore(@AuthenticationPrincipal User admin, @PathVariable String key,
                                                 @PathVariable UUID historyId) {
        return ApiResponse.<AiPromptResponse>builder().result(promptService.restore(admin, key, historyId)).build();
    }

    /** Runs the feature with unsaved guidance; every call is a paid model request, so it is rate limited. */
    @PostMapping("/{key}/preview")
    public ApiResponse<Object> preview(@AuthenticationPrincipal User admin, @PathVariable String key,
                                       @RequestBody AiPromptPreviewRequest request) {
        AiPromptKey promptKey = AiPromptService.parse(key);
        rateLimiter.checkAiPreview(admin.getId().toString());
        return ApiResponse.builder()
                .result(aiService.preview(promptKey, request.getContent(), request.getSampleText(),
                        request.getTitle(), request.getSummary(), request.getFieldType()))
                .build();
    }
}

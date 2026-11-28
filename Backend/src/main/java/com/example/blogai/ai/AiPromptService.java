package com.example.blogai.ai;

import com.example.blogai.admin.AdminAuditService;
import com.example.blogai.ai.dto.AiPromptHistoryResponse;
import com.example.blogai.ai.dto.AiPromptResponse;
import com.example.blogai.ai.entity.AiPrompt;
import com.example.blogai.ai.entity.AiPromptHistory;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prompt guidance an admin can edit (docs/admin-roadmap.md §2). A row in ai_prompts overrides the
 * default in {@link AiPromptKey}; deleting it (reset) brings the default back. Every save and reset
 * is kept in ai_prompt_history and in the admin audit log. Reads are cached in memory (one instance).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AiPromptService {

    public static final int MAX_LENGTH = 4000;

    AiPromptRepository prompts;
    AiPromptHistoryRepository history;
    AdminAuditService audit;

    /** Cached guidance per key; Optional.empty() is never stored, a missing key means "load". */
    Map<AiPromptKey, String> cache = new ConcurrentHashMap<>();

    /** The guidance in force for {@code key}: the admin's text, or the default. */
    public String guidance(AiPromptKey key) {
        return cache.computeIfAbsent(key, k -> prompts.findById(k.key())
                .map(AiPrompt::getContent)
                .orElse(k.defaultGuidance()));
    }

    /** Version of the guidance in force (0 = the default), stored on moderation reports. */
    public int version(AiPromptKey key) {
        return prompts.findById(key.key()).map(AiPrompt::getVersion).map(v -> v + 1).orElse(0);
    }

    @Transactional(readOnly = true)
    public List<AiPromptResponse> list() {
        return Arrays.stream(AiPromptKey.values()).map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public AiPromptResponse get(String key) {
        return view(parse(key));
    }

    /**
     * Saves new guidance. {@code expectedVersion} is the version the admin loaded (null when they
     * edited the default); anything else means someone saved in between: PROMPT_VERSION_CONFLICT.
     */
    @Transactional
    public AiPromptResponse update(User admin, String rawKey, String content, Integer expectedVersion) {
        AiPromptKey key = parse(rawKey);
        String text = validate(content);
        AiPrompt row = prompts.findById(key.key()).orElse(null);
        Integer current = row == null ? null : row.getVersion();
        if (!Objects.equals(current, expectedVersion)) {
            throw new AppException(ErrorCode.PROMPT_VERSION_CONFLICT);
        }
        String before = row == null ? key.defaultGuidance() : row.getContent();
        if (row == null) {
            row = AiPrompt.builder().key(key.key()).build();
        }
        row.setContent(text);
        row.setUpdatedBy(admin.getId());
        row.setUpdatedAt(Instant.now());
        prompts.saveAndFlush(row);
        history.save(AiPromptHistory.builder().key(key.key()).content(text).updatedBy(admin.getId()).build());
        audit.record(admin, "PROMPT_UPDATE", "AI_PROMPT", key.key(), Map.of("before", before, "after", text));
        evictAfterCommit(key);
        return view(key);
    }

    /** Back to the default text in code; the history keeps what was there. */
    @Transactional
    public AiPromptResponse reset(User admin, String rawKey) {
        AiPromptKey key = parse(rawKey);
        prompts.findById(key.key()).ifPresent(row -> {
            prompts.delete(row);
            history.save(AiPromptHistory.builder().key(key.key()).content(key.defaultGuidance())
                    .updatedBy(admin.getId()).build());
            audit.record(admin, "PROMPT_RESET", "AI_PROMPT", key.key(), Map.of("before", row.getContent()));
        });
        evictAfterCommit(key);
        return view(key);
    }

    @Transactional(readOnly = true)
    public List<AiPromptHistoryResponse> history(String rawKey) {
        AiPromptKey key = parse(rawKey);
        return history.findTop30ByKeyOrderByCreatedAtDesc(key.key()).stream()
                .map(h -> AiPromptHistoryResponse.builder()
                        .id(h.getId().toString())
                        .content(h.getContent())
                        .updatedBy(h.getUpdatedBy() == null ? null : h.getUpdatedBy().toString())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }

    /** Saves an earlier text again (as a new version). */
    @Transactional
    public AiPromptResponse restore(User admin, String rawKey, UUID historyId) {
        AiPromptKey key = parse(rawKey);
        AiPromptHistory h = history.findById(historyId)
                .filter(x -> x.getKey().equals(key.key()))
                .orElseThrow(() -> new AppException(ErrorCode.PROMPT_NOT_FOUND));
        Integer current = prompts.findById(key.key()).map(AiPrompt::getVersion).orElse(null);
        return update(admin, rawKey, h.getContent(), current);
    }

    // ── helpers ─────────────────────────────────────────────────

    public static AiPromptKey parse(String key) {
        return AiPromptKey.fromKey(key).orElseThrow(() -> new AppException(ErrorCode.PROMPT_NOT_FOUND));
    }

    public static String validate(String content) {
        String text = content == null ? "" : content.strip();
        if (text.isEmpty() || text.length() > MAX_LENGTH) throw new AppException(ErrorCode.PROMPT_INVALID);
        return text;
    }

    private AiPromptResponse view(AiPromptKey key) {
        AiPrompt row = prompts.findById(key.key()).orElse(null);
        return AiPromptResponse.builder()
                .key(key.key())
                .description(key.description())
                .content(row == null ? key.defaultGuidance() : row.getContent())
                .defaultContent(key.defaultGuidance())
                .customized(row != null)
                .version(row == null ? null : row.getVersion())
                .updatedBy(row == null || row.getUpdatedBy() == null ? null : row.getUpdatedBy().toString())
                .updatedAt(row == null ? null : row.getUpdatedAt())
                .contract(AIService.contractOf(key))
                .build();
    }

    private void evictAfterCommit(AiPromptKey key) {
        cache.remove(key);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) { cache.remove(key); }
            });
        }
    }
}

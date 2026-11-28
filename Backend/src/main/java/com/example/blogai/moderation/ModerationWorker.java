package com.example.blogai.moderation;

import com.example.blogai.admin.AdminNotifier;
import com.example.blogai.ai.AIProviderService;
import com.example.blogai.ai.AIService;
import com.example.blogai.ai.AiPromptKey;
import com.example.blogai.ai.AiPromptService;
import com.example.blogai.ai.dto.ModerationVerdict;
import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.moderation.entity.ModerationReport;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Sends one published story to the moderation model and applies the result
 * (docs/admin-roadmap.md §3.4). AI never acts on accounts:
 * <ul>
 *   <li>OK: nothing (the state goes back to NONE unless readers' reports keep it FLAGGED);</li>
 *   <li>REVIEW: FLAGGED, i.e. in the admin queue, still visible;</li>
 *   <li>BLOCK: HIDDEN when auto-hide is on and confidence reaches the threshold, else FLAGGED.</li>
 * </ul>
 * A failed call leaves the story PENDING; {@link ModerationScheduler} retries it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModerationWorker {

    BlogRepository blogRepository;
    ModerationReportRepository reportRepository;
    AIService aiService;
    AIProviderService provider;
    AiPromptService promptService;
    ModerationSettings settings;
    AdminNotifier notifier;
    MeterRegistry meterRegistry;

    @Async
    @Transactional
    public void check(UUID blogId) {
        Blog blog = blogRepository.findById(blogId).orElse(null);
        if (blog == null || blog.getStatus() != BlogStatus.PUBLISHED) return;
        if (blog.getModerationState() == ModerationState.HIDDEN) return;

        String hash = ModerationService.contentHash(blog);
        if (hash.equals(blog.getModeratedHash()) && blog.getModerationState() != ModerationState.PENDING) return;

        ModerationVerdict verdict;
        try {
            verdict = aiService.moderate(blog.getTitle(), blog.getSummary(), ModerationService.plainText(blog.getContent()));
        } catch (Exception e) {
            // stays PENDING (or FLAGGED); the scheduler tries again later
            log.warn("Moderation of blog {} failed: {}", blogId, e.getMessage());
            meterRegistry.counter("codequill.moderation.verdicts", "verdict", "ERROR").increment();
            return;
        }
        meterRegistry.counter("codequill.moderation.verdicts", "verdict", verdict.getVerdict()).increment();

        boolean ok = "OK".equals(verdict.getVerdict());
        reportRepository.save(ModerationReport.builder()
                .blog(blog)
                .source(ModerationReport.Source.AI)
                .verdict(verdict.getVerdict())
                .categories(String.join(",", verdict.getCategories()))
                .confidence(verdict.getConfidence())
                .evidence(verdict.getEvidence())
                .reason(verdict.getReason())
                .model(provider.model())
                .promptVersion(promptService.version(AiPromptKey.MODERATION))
                .contentHash(hash)
                .status(ok ? ModerationReport.Status.RESOLVED : ModerationReport.Status.OPEN)
                .build());

        ModerationState next = nextState(blog, verdict);
        blogRepository.updateModeration(blogId, next, hash);
        if (next == ModerationState.HIDDEN) {
            notifier.notifyAfterCommit(blog.getAuthor().getId(), "BLOG_HIDDEN", verdict.getReason(), blogId.toString());
        }
    }

    private ModerationState nextState(Blog blog, ModerationVerdict v) {
        boolean readersReported = reportRepository.countByBlogIdAndSourceAndStatus(
                blog.getId(), ModerationReport.Source.USER_REPORT, ModerationReport.Status.OPEN) >= settings.getReportsToFlag();
        return switch (v.getVerdict()) {
            case "BLOCK" -> settings.isAutoHide() && v.getConfidence() >= settings.getHideThreshold()
                    ? ModerationState.HIDDEN : ModerationState.FLAGGED;
            case "REVIEW" -> ModerationState.FLAGGED;
            default -> readersReported || blog.getModerationState() == ModerationState.FLAGGED && hasOpenReports(blog)
                    ? ModerationState.FLAGGED : ModerationState.NONE;
        };
    }

    private boolean hasOpenReports(Blog blog) {
        return reportRepository.existsByBlogIdAndSourceAndStatus(blog.getId(), ModerationReport.Source.USER_REPORT, ModerationReport.Status.OPEN)
                || reportRepository.existsByBlogIdAndSourceAndStatus(blog.getId(), ModerationReport.Source.AI, ModerationReport.Status.OPEN);
    }
}

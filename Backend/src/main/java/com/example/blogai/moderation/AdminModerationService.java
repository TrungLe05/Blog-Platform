package com.example.blogai.moderation;

import com.example.blogai.admin.AdminAuditService;
import com.example.blogai.admin.AdminNotifier;
import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.common.response.PagedResponse;
import com.example.blogai.moderation.dto.BlogReviewResponse;
import com.example.blogai.moderation.dto.DecisionRequest;
import com.example.blogai.moderation.dto.ReportResponse;
import com.example.blogai.moderation.entity.ModerationReport;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The admin moderation queue and decisions (docs/admin-roadmap.md §3.4, §4.1). */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminModerationService {

    ModerationReportRepository reportRepository;
    BlogRepository blogRepository;
    AdminAuditService audit;
    AdminNotifier notifier;

    @Transactional(readOnly = true)
    public PagedResponse<ReportResponse> queue(ModerationReport.Status status, ModerationReport.Source source, int page, int size) {
        var statuses = status == null ? EnumSet.allOf(ModerationReport.Status.class) : EnumSet.of(status);
        var sources = source == null ? EnumSet.allOf(ModerationReport.Source.class) : EnumSet.of(source);
        var result = reportRepository.findQueue(statuses, sources,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return PagedResponse.of(result.map(AdminModerationService::toResponse));
    }

    @Transactional(readOnly = true)
    public BlogReviewResponse review(UUID blogId) {
        Blog blog = find(blogId);
        User author = blog.getAuthor();
        return BlogReviewResponse.builder()
                .blogId(blog.getId().toString())
                .title(blog.getTitle())
                .summary(blog.getSummary())
                .content(blog.getContent())
                .coverImageUrl(blog.getCoverImageUrl())
                .status(blog.getStatus().name())
                .moderationState(blog.getModerationState().name())
                .updatedAt(blog.getUpdatedAt())
                .authorId(author.getId().toString())
                .authorName(author.getFullName())
                .authorEmail(author.getEmail())
                .authorStatus(author.getStatus().name())
                .reports(reportRepository.findByBlogIdOrderByCreatedAtDesc(blogId).stream()
                        .map(AdminModerationService::toResponse).toList())
                .build();
    }

    @Transactional
    public BlogReviewResponse decide(User admin, UUID blogId, DecisionRequest request) {
        Blog blog = find(blogId);
        ModerationState before = blog.getModerationState();
        UUID authorId = blog.getAuthor().getId(); // read before the bulk updates detach the entity
        String hash = ModerationService.contentHash(blog);
        String note = request.getNote() == null || request.getNote().isBlank() ? null : request.getNote().strip();

        ModerationState after;
        ModerationReport.Resolution resolution;
        if (request.getAction() == DecisionRequest.Action.HIDE) {
            after = ModerationState.HIDDEN;
            resolution = ModerationReport.Resolution.HIDE;
        } else {
            after = ModerationState.CLEARED;
            resolution = before == ModerationState.HIDDEN ? ModerationReport.Resolution.RESTORE : ModerationReport.Resolution.KEEP;
        }
        // CLEARED keeps the checked hash, so the same text is not sent to the model again
        blogRepository.updateModeration(blogId, after, hash);
        int closed = reportRepository.resolveOpen(blogId, resolution, note, admin.getId(), Instant.now());

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("before", before.name());
        details.put("after", after.name());
        details.put("note", note);
        details.put("reportsClosed", closed);
        audit.record(admin, "BLOG_" + resolution.name(), "BLOG", blogId, details);

        if (after == ModerationState.HIDDEN && before != ModerationState.HIDDEN) {
            notifier.notifyAfterCommit(authorId, "BLOG_HIDDEN", note, blogId.toString());
        } else if (resolution == ModerationReport.Resolution.RESTORE) {
            notifier.notifyAfterCommit(authorId, "BLOG_RESTORED", note, blogId.toString());
        }
        return review(blogId);
    }

    private Blog find(UUID blogId) {
        return blogRepository.findById(blogId).orElseThrow(() -> new AppException(ErrorCode.BLOG_NOT_EXISTED));
    }

    static ReportResponse toResponse(ModerationReport r) {
        Blog b = r.getBlog();
        return ReportResponse.builder()
                .id(r.getId().toString())
                .blogId(b.getId().toString())
                .blogTitle(b.getTitle())
                .blogModerationState(b.getModerationState().name())
                .authorId(b.getAuthor().getId().toString())
                .authorName(b.getAuthor().getFullName())
                .source(r.getSource().name())
                .verdict(r.getVerdict())
                .categories(r.getCategories() == null || r.getCategories().isBlank()
                        ? List.of() : Arrays.asList(r.getCategories().split(",")))
                .confidence(r.getConfidence())
                .evidence(r.getEvidence())
                .reason(r.getReason())
                .model(r.getModel())
                .promptVersion(r.getPromptVersion())
                .reporterId(r.getReporterId() == null ? null : r.getReporterId().toString())
                .status(r.getStatus().name())
                .resolution(r.getResolution() == null ? null : r.getResolution().name())
                .resolutionNote(r.getResolutionNote())
                .resolvedAt(r.getResolvedAt())
                .createdAt(r.getCreatedAt())
                .build();
    }
}

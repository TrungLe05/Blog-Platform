package com.example.blogai.moderation;

import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.moderation.dto.ReportRequest;
import com.example.blogai.moderation.entity.ModerationReport;
import com.example.blogai.user.entity.User;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Readers report stories; authors appeal a hidden one (docs/admin-roadmap.md §3.5).
 * Both are rate limited in the controller.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ReportService {

    BlogRepository blogRepository;
    ModerationReportRepository reportRepository;
    ModerationSettings settings;

    @Transactional
    public void report(User reader, UUID blogId, ReportRequest request) {
        if (request.getCategory() == null) throw new AppException(ErrorCode.INVALID_REQUEST);
        Blog blog = blogRepository.findById(blogId)
                .filter(b -> b.getStatus() == BlogStatus.PUBLISHED && b.getModerationState() != ModerationState.HIDDEN)
                .orElseThrow(() -> new AppException(ErrorCode.BLOG_NOT_EXISTED));
        if (blog.getAuthor().getId().equals(reader.getId())) throw new AppException(ErrorCode.CANNOT_REPORT_OWN_BLOG);
        if (reportRepository.existsByBlogIdAndReporterIdAndSource(blogId, reader.getId(), ModerationReport.Source.USER_REPORT)) {
            throw new AppException(ErrorCode.REPORT_ALREADY_SUBMITTED);
        }
        try {
            reportRepository.saveAndFlush(ModerationReport.builder()
                    .blog(blog)
                    .source(ModerationReport.Source.USER_REPORT)
                    .categories(request.getCategory())
                    .reason(trim(request.getNote()))
                    .reporterId(reader.getId())
                    .status(ModerationReport.Status.OPEN)
                    .build());
        } catch (DataIntegrityViolationException e) { // two clicks at once: unique index
            throw new AppException(ErrorCode.REPORT_ALREADY_SUBMITTED);
        }
        long open = reportRepository.countByBlogIdAndSourceAndStatus(
                blogId, ModerationReport.Source.USER_REPORT, ModerationReport.Status.OPEN);
        if (open >= settings.getReportsToFlag()
                && (blog.getModerationState() == ModerationState.NONE || blog.getModerationState() == ModerationState.CLEARED)) {
            blogRepository.updateModerationState(blogId, ModerationState.FLAGGED);
        }
    }

    @Transactional
    public void appeal(User author, UUID blogId, ReportRequest request) {
        Blog blog = blogRepository.findById(blogId)
                .filter(b -> b.getAuthor().getId().equals(author.getId()))
                .orElseThrow(() -> new AppException(ErrorCode.BLOG_NOT_EXISTED));
        if (blog.getModerationState() != ModerationState.HIDDEN) throw new AppException(ErrorCode.BLOG_NOT_HIDDEN);
        if (request.getNote() == null || request.getNote().isBlank()) throw new AppException(ErrorCode.REASON_REQUIRED);
        if (reportRepository.existsByBlogIdAndSourceAndStatus(blogId, ModerationReport.Source.APPEAL, ModerationReport.Status.OPEN)) {
            throw new AppException(ErrorCode.APPEAL_ALREADY_OPEN);
        }
        reportRepository.save(ModerationReport.builder()
                .blog(blog)
                .source(ModerationReport.Source.APPEAL)
                .reason(trim(request.getNote()))
                .reporterId(author.getId())
                .status(ModerationReport.Status.OPEN)
                .build());
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}

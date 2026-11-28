package com.example.blogai.moderation;

import com.example.blogai.moderation.entity.ModerationReport;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ModerationReportRepository extends JpaRepository<ModerationReport, UUID> {

    /** The admin queue, newest first, with the story and its author loaded. */
    @Query(value = """
            SELECT r FROM ModerationReport r JOIN FETCH r.blog b JOIN FETCH b.author
            WHERE r.status IN :statuses AND r.source IN :sources
            ORDER BY r.createdAt DESC
            """,
            countQuery = "SELECT COUNT(r) FROM ModerationReport r WHERE r.status IN :statuses AND r.source IN :sources")
    Page<ModerationReport> findQueue(@Param("statuses") Collection<ModerationReport.Status> statuses,
                                     @Param("sources") Collection<ModerationReport.Source> sources,
                                     Pageable pageable);

    List<ModerationReport> findByBlogIdOrderByCreatedAtDesc(UUID blogId);

    boolean existsByBlogIdAndReporterIdAndSource(UUID blogId, UUID reporterId, ModerationReport.Source source);

    boolean existsByBlogIdAndSourceAndStatus(UUID blogId, ModerationReport.Source source, ModerationReport.Status status);

    long countByBlogIdAndSourceAndStatus(UUID blogId, ModerationReport.Source source, ModerationReport.Status status);

    long countByStatus(ModerationReport.Status status);

    long countBySourceAndCreatedAtAfter(ModerationReport.Source source, Instant after);

    /** Closes every open report of a story with the admin's decision. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ModerationReport r
            SET r.status = com.example.blogai.moderation.entity.ModerationReport.Status.RESOLVED,
                r.resolution = :resolution, r.resolutionNote = :note, r.resolvedBy = :adminId, r.resolvedAt = :now
            WHERE r.blog.id = :blogId AND r.status = com.example.blogai.moderation.entity.ModerationReport.Status.OPEN
            """)
    int resolveOpen(@Param("blogId") UUID blogId,
                    @Param("resolution") ModerationReport.Resolution resolution,
                    @Param("note") String note,
                    @Param("adminId") UUID adminId,
                    @Param("now") Instant now);
}

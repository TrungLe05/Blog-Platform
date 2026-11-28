package com.example.blogai.blog;

import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.BlogTag;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.user.entity.User;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface BlogRepository extends JpaRepository<Blog, UUID> {
    List<Blog> findByAuthor(User user);
    List<Blog> findByAuthorIdAndStatus(UUID authorId, BlogStatus status);

    /** Public feed: published and not hidden by moderation, newest first. */
    default List<Blog> findPublicFeed() {
        return findByStatusAndModerationStateNotOrderByCreatedAtDesc(BlogStatus.PUBLISHED, ModerationState.HIDDEN);
    }

    List<Blog> findByStatusAndModerationStateNotOrderByCreatedAtDesc(BlogStatus status, ModerationState excluded);

    /** A writer's public stories (their profile page): published and not hidden. */
    List<Blog> findByAuthorIdAndStatusAndModerationStateNot(UUID authorId, BlogStatus status, ModerationState excluded);

    long countByAuthorIdAndStatus(UUID authorId, BlogStatus status);

    /**
     * id and last change of every public story, newest change first (sitemap.xml). Called with
     * PUBLISHED and HIDDEN: a BlogStatus literal in JPQL is cast to a type that does not exist for
     * the Postgres enum blog_status, so the values go in as parameters.
     */
    @Query("""
            SELECT b.id AS id, b.updatedAt AS updatedAt FROM Blog b
            WHERE b.status = :status AND b.moderationState <> :hidden
            ORDER BY b.updatedAt DESC
            """)
    List<SitemapEntry> findSitemapEntries(@Param("status") BlogStatus status,
                                          @Param("hidden") ModerationState hidden,
                                          Pageable pageable);

    interface SitemapEntry {
        UUID getId();
        Instant getUpdatedAt();
    }

    long countByAuthorIdAndModerationState(UUID authorId, ModerationState state);

    long countByStatus(BlogStatus status);

    long countByModerationState(ModerationState state);

    long countByStatusAndCreatedAtAfter(BlogStatus status, java.time.Instant after);

    List<Blog> findTop50ByModerationStateOrderByUpdatedAtAsc(ModerationState state);

    /**
     * Moderation changes only these columns, never the whole row: the async check must not
     * overwrite an edit the author saved meanwhile, nor bump updated_at.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Blog b SET b.moderationState = :state WHERE b.id = :id")
    int updateModerationState(@Param("id") UUID id, @Param("state") ModerationState state);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Blog b SET b.moderationState = :state, b.moderatedHash = :hash WHERE b.id = :id")
    int updateModeration(@Param("id") UUID id, @Param("state") ModerationState state, @Param("hash") String hash);

    @Query("""
            SELECT DISTINCT b FROM Blog b JOIN b.blogTags bt
            WHERE bt.tag.tag IN :tags AND b.id <> :currentBlogId AND b.status = :status
              AND b.moderationState <> com.example.blogai.blog.entity.ModerationState.HIDDEN
            """)
    List<Blog> findBlogsByTagList(@Param("tags") Set<String> tags,
                                  @Param("currentBlogId") UUID currentBlogId,
                                  @Param("status") BlogStatus status);

    @Modifying
    @Query("UPDATE Blog b SET b.viewCount = b.viewCount + 1 WHERE b.id = :blogId")
    void incrementViewCount(@Param("blogId") UUID blogId);

    /** Top 4 bài publish nhiều lượt xem nhất (trước đây không có LIMIT, trả toàn bộ — audit M-8). */
    List<Blog> findTop4ByStatusAndModerationStateNotOrderByViewCountDesc(BlogStatus status, ModerationState excluded);

}

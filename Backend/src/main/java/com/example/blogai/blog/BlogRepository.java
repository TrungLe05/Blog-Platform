package com.example.blogai.blog;

import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.BlogTag;
import com.example.blogai.user.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface BlogRepository extends JpaRepository<Blog, UUID> {
    List<Blog> findByAuthor(User user);
    List<Blog> findByAuthorIdAndStatus(UUID authorId, BlogStatus status);

    /** Public feed: chỉ bài đã publish, mới nhất trước. */
    List<Blog> findByStatusOrderByCreatedAtDesc(BlogStatus status);

    @Query("""
            SELECT DISTINCT b FROM Blog b JOIN b.blogTags bt
            WHERE bt.tag.tag IN :tags AND b.id <> :currentBlogId AND b.status = :status
            """)
    List<Blog> findBlogsByTagList(@Param("tags") Set<String> tags,
                                  @Param("currentBlogId") UUID currentBlogId,
                                  @Param("status") BlogStatus status);

    @Modifying
    @Query("UPDATE Blog b SET b.viewCount = b.viewCount + 1 WHERE b.id = :blogId")
    void incrementViewCount(@Param("blogId") UUID blogId);

    /** Top 4 bài publish nhiều lượt xem nhất (trước đây không có LIMIT, trả toàn bộ — audit M-8). */
    List<Blog> findTop4ByStatusOrderByViewCountDesc(BlogStatus status);

}

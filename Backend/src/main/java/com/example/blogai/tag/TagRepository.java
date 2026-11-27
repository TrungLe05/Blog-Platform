package com.example.blogai.tag;

import com.example.blogai.tag.entity.Tag;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Set;

@Repository
public interface TagRepository extends JpaRepository<Tag, String> {
    Set<Tag> findAllByTagIn(Set<String> tags);
    List<Tag> findAllByGroupName(String groupName);

    /** Creates a free tag; a concurrent insert of the same name is not an error. */
    @Modifying
    @Query(value = "INSERT INTO tags (tag) VALUES (:tag) ON CONFLICT (tag) DO NOTHING", nativeQuery = true)
    void insertIfAbsent(@Param("tag") String tag);

    /**
     * Suggestions for a normalized query: names starting with it first, then names containing it,
     * each ordered by published posts. With an empty query: the most used tags, then curated ones.
     * Rows: tag, group_name, published post count.
     */
    @Query(value = """
        SELECT t.tag, t.group_name, COUNT(b.id) AS posts
        FROM tags t
        LEFT JOIN blog_tags bt ON bt.tag = t.tag
        LEFT JOIN blogs b ON b.id = bt.blog_id AND b.status = 'PUBLISHED'
        WHERE :q = '' OR t.tag LIKE '%' || :q || '%'
        GROUP BY t.tag, t.group_name
        HAVING :q <> '' OR t.group_name IS NOT NULL OR COUNT(b.id) > 0
        ORDER BY CASE WHEN :q <> '' AND t.tag LIKE :q || '%' THEN 0 ELSE 1 END,
                 posts DESC, (t.group_name IS NULL), t.tag
        LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> suggest(@Param("q") String q, @Param("limit") int limit);
}

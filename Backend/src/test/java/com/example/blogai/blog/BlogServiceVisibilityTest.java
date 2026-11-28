package com.example.blogai.blog;

import com.example.blogai.blog.dto.BlogResponse;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.follow.FollowRepository;
import com.example.blogai.user.UserMapper;
import com.example.blogai.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Audit H-2 (drafts must stay private) and M-8 (top-viewed list is capped at 4). */
@ExtendWith(MockitoExtension.class)
class BlogServiceVisibilityTest {

    @Mock BlogRepository blogRepository;
    @Mock BlogMapper blogMapper;
    @Mock UserMapper userMapper;
    @Mock BlogTagRepository blogTagRepository;
    @Mock BlogLikeRepository blogLikeRepository;
    @Mock BlogViewRepository blogViewRepository;
    @Mock FollowRepository followRepository;

    @InjectMocks BlogService blogService;

    UUID blogId;
    String authorId;
    String otherUserId;
    Blog blog;

    @BeforeEach
    void setUp() {
        blogId = UUID.randomUUID();
        User author = new User();
        author.setId(UUID.randomUUID());
        authorId = author.getId().toString();
        otherUserId = UUID.randomUUID().toString();

        blog = new Blog();
        blog.setId(blogId);
        blog.setAuthor(author);
        blog.setStatus(BlogStatus.DRAFT);
    }

    private void blogExists() {
        when(blogRepository.findById(blogId)).thenReturn(Optional.of(blog));
    }

    private void responseCanBeBuilt() {
        when(blogMapper.toResponse(any(Blog.class))).thenReturn(new BlogResponse());
    }

    private static void assertNotFound(Throwable t) {
        assertThat(t).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BLOG_NOT_EXISTED));
    }

    // ── detail ──────────────────────────────────────────────────

    @Test
    void otherUserCannotReadDraft() {
        blogExists();

        assertThatThrownBy(() -> blogService.getBlogByBlogId(blogId, otherUserId))
                .satisfies(BlogServiceVisibilityTest::assertNotFound);
        verifyNoInteractions(blogMapper);
    }

    @Test
    void anonymousCannotReadDraft() {
        blogExists();

        assertThatThrownBy(() -> blogService.getBlogByBlogId(blogId, null))
                .satisfies(BlogServiceVisibilityTest::assertNotFound);
    }

    @Test
    void authorCanReadOwnDraft() {
        blogExists();
        responseCanBeBuilt();

        BlogResponse response = blogService.getBlogByBlogId(blogId, authorId);

        assertThat(response.getBlogStatus()).isEqualTo("DRAFT");
    }

    @Test
    void anyoneCanReadPublishedBlog() {
        blog.setStatus(BlogStatus.PUBLISHED);
        blogExists();
        responseCanBeBuilt();

        BlogResponse response = blogService.getBlogByBlogId(blogId, otherUserId);

        assertThat(response.getBlogStatus()).isEqualTo("PUBLISHED");
    }

    // ── interactions on someone else's draft ────────────────────

    @Test
    void otherUserCannotLikeDraft() {
        blogExists();

        assertThatThrownBy(() -> blogService.toggleLike(blogId, otherUserId))
                .satisfies(BlogServiceVisibilityTest::assertNotFound);
        verifyNoInteractions(blogLikeRepository);
    }

    @Test
    void otherUserCannotViewDraft() {
        blogExists();

        assertThatThrownBy(() -> blogService.incrementView(blogId, otherUserId))
                .satisfies(BlogServiceVisibilityTest::assertNotFound);
        verifyNoInteractions(blogViewRepository);
        verify(blogRepository, never()).incrementViewCount(any());
    }

    // ── lists ───────────────────────────────────────────────────

    @Test
    void feedOnlyQueriesPublishedBlogs() {
        when(blogRepository.findPublicFeed()).thenReturn(List.of());

        assertThat(blogService.getAllBlogs()).isEmpty();

        verify(blogRepository).findPublicFeed();
        verify(blogRepository, never()).findAll();
    }

    @Test
    void relatedOnlyQueriesPublishedBlogs() {
        Set<String> tags = Set.of("java");
        UUID current = UUID.randomUUID();
        when(blogRepository.findBlogsByTagList(tags, current, BlogStatus.PUBLISHED)).thenReturn(List.of());

        assertThat(blogService.relatedBlog(tags, current)).isEmpty();

        verify(blogRepository).findBlogsByTagList(tags, current, BlogStatus.PUBLISHED);
    }

    @Test
    void topViewedUsesTop4PublishedQuery() {
        when(blogRepository.findTop4ByStatusAndModerationStateNotOrderByViewCountDesc(BlogStatus.PUBLISHED, com.example.blogai.blog.entity.ModerationState.HIDDEN)).thenReturn(List.of());

        assertThat(blogService.get4BlogViewest()).isEmpty();

        verify(blogRepository).findTop4ByStatusAndModerationStateNotOrderByViewCountDesc(BlogStatus.PUBLISHED, com.example.blogai.blog.entity.ModerationState.HIDDEN);
    }
}

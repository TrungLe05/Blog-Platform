package com.example.blogai.blog;

import com.example.blogai.blog.dto.UpdateBlogRequest;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.storage.CloudinaryStorageService;
import com.example.blogai.tag.TagRepository;
import com.example.blogai.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Audit H-1: only the author may update, publish or delete a blog. */
@ExtendWith(MockitoExtension.class)
class BlogServiceOwnershipTest {

    @Mock BlogRepository blogRepository;
    @Mock BlogMapper blogMapper;
    @Mock TagRepository tagRepository;
    @Mock CloudinaryStorageService cloudinaryStorageService;
    @Mock HtmlImageProcessor htmlImageProcessor;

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

    private static void assertAccessDenied(Throwable t) {
        assertThat(t).isInstanceOf(AppException.class);
        assertThat(((AppException) t).getErrorCode()).isEqualTo(ErrorCode.POST_ACCESS_DENIED);
    }

    @Test
    void nonAuthorCannotDelete() {
        blogExists();

        assertThatThrownBy(() -> blogService.deleteBlog(blogId, otherUserId))
                .satisfies(BlogServiceOwnershipTest::assertAccessDenied);

        verify(blogRepository, never()).delete(any(Blog.class));
        verify(blogRepository, never()).deleteById(any());
        verifyNoInteractions(cloudinaryStorageService);
    }

    @Test
    void authorCanDelete() {
        blogExists();

        blogService.deleteBlog(blogId, authorId);

        verify(blogRepository).delete(blog);
        verify(cloudinaryStorageService).deleteBlogFolder(blogId.toString());
    }

    @Test
    void deletingMissingBlogReportsNotFound() {
        when(blogRepository.findById(blogId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> blogService.deleteBlog(blogId, authorId))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BLOG_NOT_EXISTED));
        verifyNoInteractions(cloudinaryStorageService);
    }

    @Test
    void nonAuthorCannotPublish() {
        blogExists();

        assertThatThrownBy(() -> blogService.publishBlog(blogId, otherUserId))
                .satisfies(BlogServiceOwnershipTest::assertAccessDenied);

        assertThat(blog.getStatus()).isEqualTo(BlogStatus.DRAFT);
        verify(blogRepository, never()).save(any());
    }

    @Test
    void nonAuthorCannotUpdate() {
        blogExists();
        UpdateBlogRequest request = new UpdateBlogRequest();
        request.setTitle("Hacked");

        assertThatThrownBy(() -> blogService.updateBlog(blogId, request, otherUserId))
                .satisfies(BlogServiceOwnershipTest::assertAccessDenied);

        // Rejected before the entity is touched: no mapping, no image upload, no save
        verifyNoInteractions(blogMapper, tagRepository, htmlImageProcessor, cloudinaryStorageService);
        verify(blogRepository, never()).save(any());
    }

    @Test
    void missingUserIdIsDenied() {
        blogExists();

        assertThatThrownBy(() -> blogService.deleteBlog(blogId, null))
                .satisfies(BlogServiceOwnershipTest::assertAccessDenied);
    }
}

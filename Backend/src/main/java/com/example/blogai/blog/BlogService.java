package com.example.blogai.blog;

import com.example.blogai.blog.dto.BlogResponse;
import com.example.blogai.blog.dto.CreateBlogRequest;
import com.example.blogai.blog.dto.UpdateBlogRequest;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.BlogTag;
import com.example.blogai.blog.entity.BlogTagId;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.follow.FollowRepository;
import com.example.blogai.storage.S3StorageService;
import com.example.blogai.tag.TagMapper;
import com.example.blogai.tag.TagNames;
import com.example.blogai.tag.TagRepository;
import com.example.blogai.tag.entity.Tag;
import com.example.blogai.user.UserMapper;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.User;

import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
@Service
public class BlogService {

    BlogRepository blogRepository;
    BlogMapper blogMapper;
    UserRepository userRepository;
    S3StorageService storageService;
    UserMapper userMapper;
    TagRepository tagRepository;
    BlogTagRepository blogTagRepository;
    TagMapper tagMapper;
    HtmlImageProcessor htmlImageProcessor;
    BlogHtmlSanitizer blogHtmlSanitizer;
    BlogLikeRepository blogLikeRepository;
    BlogViewRepository blogViewRepository;
    FollowRepository followRepository;
    /** Published text goes to the moderation model after commit (docs/admin-roadmap.md §3.3). */
    com.example.blogai.moderation.ModerationService moderationService;


    // ==================== PRIVATE HELPERS ====================

    /** Blog đã tồn tại và người gọi là tác giả, nếu không ném lỗi trước khi sửa gì. */
    private Blog findOwnedBlog(UUID blogId, String currentUserId) {
        Blog blog = findBlog(blogId);
        if (currentUserId == null
                || !blog.getAuthor().getId().equals(UUID.fromString(currentUserId))) {
            throw new AppException(ErrorCode.POST_ACCESS_DENIED);
        }
        return blog;
    }

    /**
     * Blog mà người gọi được phép xem: bài đã publish, hoặc bài nháp của chính họ.
     * Nháp của người khác trả BLOG_NOT_EXISTED để không lộ cả việc bài tồn tại.
     */
    private Blog findVisibleBlog(UUID blogId, String currentUserId) {
        Blog blog = findBlog(blogId);
        boolean isAuthor = currentUserId != null
                && blog.getAuthor().getId().equals(UUID.fromString(currentUserId));
        if (blog.getStatus() != BlogStatus.PUBLISHED && !isAuthor) {
            throw new AppException(ErrorCode.BLOG_NOT_EXISTED);
        }
        // hidden by moderation: like a draft, only the author sees it (admin-roadmap §3.4)
        if (blog.getModerationState() == ModerationState.HIDDEN && !isAuthor) {
            throw new AppException(ErrorCode.BLOG_NOT_EXISTED);
        }
        return blog;
    }

    private User findUser(String userId) {
        return userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
    }

    private Blog findBlog(UUID blogId) {
        return blogRepository.findById(blogId)
                .orElseThrow(() -> new AppException(ErrorCode.BLOG_NOT_EXISTED));
    }

    /**
     * Normalizes the requested tags ("Spring Boot" → "spring-boot"), creates the ones that do not
     * exist yet (free tags, no group) and returns them by name.
     */
    private Map<String, Tag> resolveTags(Set<String> requestTags) {
        Set<String> names = new LinkedHashSet<>();
        for (String raw : requestTags == null ? Set.<String>of() : requestTags) {
            String name = TagNames.normalize(raw);
            if (!TagNames.isValid(name)) throw new AppException(ErrorCode.INVALID_TAG);
            names.add(name);
        }
        if (names.size() > TagNames.MAX_PER_BLOG) throw new AppException(ErrorCode.TAG_LIMIT_EXCEEDED);
        if (names.isEmpty()) return Map.of();

        names.forEach(tagRepository::insertIfAbsent);
        return tagRepository.findAllByTagIn(names)
                .stream()
                .collect(Collectors.toMap(Tag::getTag, t -> t));
    }

    private void saveBlogTags(Blog blog, Map<String, Tag> validTagMap) {
        Set<BlogTag> blogTags = validTagMap.entrySet().stream()
                .map(entry -> BlogTag.builder()
                        .id(BlogTagId.builder()
                                .blogId(blog.getId())
                                .tag(entry.getKey())
                                .build())
                        .blog(blog)
                        .tag(entry.getValue())
                        .build())
                .collect(Collectors.toSet());
        blogTagRepository.saveAll(blogTags);
    }

    private String uploadCoverImage(MultipartFile file, String blogId) {
        try {
            if (file != null && !file.isEmpty()) {
                return storageService.uploadCoverImage(file, blogId);
            }
        } catch (IOException e) {
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
        return null;
    }

    private BlogResponse buildResponse(Blog blog, UUID currentUserId) {
        DateTimeFormatter dt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
                .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
        BlogResponse response = blogMapper.toResponse(blog);
        response.setCreatedAt(dt.format(blog.getCreatedAt()));
        boolean isFollowing = currentUserId != null &&
                followRepository.existsByFollowerIdAndFollowingId(
                        currentUserId, blog.getAuthor().getId());

        response.setAuthor(userMapper.toPublicResponse(blog.getAuthor(), isFollowing));
        response.setBlogStatus(blog.getStatus().name());
        response.setTags(getTagsByBlogId(blog.getId()));
        return response;
    }
    private BlogResponse buildResponse(Blog blog) {
        return buildResponse(blog, null);
    }
    private List<String> getTagsByBlogId(UUID blogId) {
        return blogTagRepository.findAllByIdBlogId(blogId)
                .stream()
                .map(blogTag -> blogTag.getTag().getTag())
                .toList();
    }

    private void setLikeInfo(BlogResponse response, UUID blogId, String currentUserId) {
        response.setLikeCount(blogLikeRepository.countByIdBlogId(blogId));
        if (currentUserId != null) {
            response.setLikedByCurrentUser(
                    blogLikeRepository.existsByIdBlogIdAndIdUserId(
                            blogId, UUID.fromString(currentUserId)
                    )
            );
        }
    }


    // ==================== PUBLIC METHODS ====================

    @Transactional
    public BlogResponse saveDraft(CreateBlogRequest request, String userId) {
        return saveBlogFactory(request, userId, BlogStatus.DRAFT);
    }

    @Transactional
    public BlogResponse savePublish(CreateBlogRequest request, String userId) {
        if (request.getCoverImageUrl() == null || request.getCoverImageUrl().isEmpty()) {
            throw new AppException(ErrorCode.BLOG_COVER_IMAGE_REQUIRED);
        }
        return saveBlogFactory(request, userId, BlogStatus.PUBLISHED);
    }


    private BlogResponse saveBlogFactory(CreateBlogRequest request, String userId, BlogStatus blogStatus){
        User author = findUser(userId);
        Map<String, Tag> validTagMap = resolveTags(request.getTags());

        // 1. Tạo blog rỗng trước → lấy blogId
        Blog blog = blogMapper.toBlog(request);
        blog.setAuthor(author);
        blog.setStatus(blogStatus);
        blog.setContent("");        // tạm rỗng
        blog.setCoverImageUrl(null);
        blogRepository.save(blog); // flush để có ID

        String blogId = blog.getId().toString();

        // 2. Process & upload ảnh trong content theo blogId
        String processedContent = htmlImageProcessor
                .processAndUploadImages(request.getContent(), userId, blogId);
        blog.setContent(blogHtmlSanitizer.sanitize(processedContent));

        // 3. Upload cover image theo blogId
        String coverUrl = uploadCoverImage(request.getCoverImageUrl(), blogId);
        if (coverUrl != null) blog.setCoverImageUrl(coverUrl);

        // 4. Update blog với đầy đủ data
        if (blogStatus == BlogStatus.PUBLISHED) moderationService.requestCheck(blog);
        blogRepository.save(blog);
        saveBlogTags(blog, validTagMap);

        BlogResponse response = buildResponse(blog);
        response.setTags(new ArrayList<>(validTagMap.keySet()));
        return response;
    }

    public List<BlogResponse> getAllBlogs() {
        return blogRepository.findPublicFeed().stream()
                .map(blog -> {
                    BlogResponse response = buildResponse(blog);
                    response.setTags(getTagsByBlogId(blog.getId()));
                    return response;
                })
                .toList();
    }


    public List<BlogResponse> getAllBlogDraft(String authorId) {
        return blogRepository
                .findByAuthorIdAndStatus(UUID.fromString(authorId), BlogStatus.DRAFT)
                .stream()
                .map(blog -> {
                    BlogResponse response = buildResponse(blog);
                    response.setTags(getTagsByBlogId(blog.getId()));
                    response.setModerationState(blog.getModerationState().name());
                    return response;
                })
                .toList();
    }

    public List<BlogResponse> getAllBlogPublish(String authorId) {
        return blogRepository
                .findByAuthorIdAndStatus(UUID.fromString(authorId), BlogStatus.PUBLISHED)
                .stream()
                .map(blog -> {
                    BlogResponse response = buildResponse(blog);
                    response.setTags(getTagsByBlogId(blog.getId()));
                    response.setModerationState(blog.getModerationState().name());
                    return response;
                })
                .toList();
    }

    public BlogResponse getBlogByBlogId(UUID blogId, String currentUserId) {
        Blog blog = findVisibleBlog(blogId, currentUserId);
        UUID uid = currentUserId != null ? UUID.fromString(currentUserId) : null;

        BlogResponse response = buildResponse(blog, uid);
        response.setTags(getTagsByBlogId(blogId));
        setLikeInfo(response, blogId, currentUserId);
        if (uid != null && blog.getAuthor().getId().equals(uid)) {
            response.setModerationState(blog.getModerationState().name());
        }
        return response;
    }

    public List<BlogResponse> getAllBlogsByAuthor(String authorId) {
        User user = findUser(authorId);
        return blogRepository.findByAuthor(user).stream()
                .map(blog -> {
                    BlogResponse response = buildResponse(blog);
                    response.setTags(getTagsByBlogId(blog.getId()));
                    response.setModerationState(blog.getModerationState().name());
                    return response;
                })
                .toList();
    }

    @Transactional
    public BlogResponse updateBlog(UUID blogId, UpdateBlogRequest request, String currentUserId) {
        Blog blog = findOwnedBlog(blogId, currentUserId);
        Map<String, Tag> validTagMap = resolveTags(request.getTags());

        blogMapper.updateBlog(blog, request);

        String processedContent = htmlImageProcessor
                .processAndUploadImages(request.getContent(), blog.getAuthor().getId().toString(), blogId.toString());
        blog.setContent(blogHtmlSanitizer.sanitize(processedContent));

        // Update cover image
        String imageUrl = uploadCoverImage(request.getCoverImageUrl(), blogId.toString());
        if (imageUrl != null) {
            if (blog.getCoverImageUrl() != null) storageService.delete(blog.getCoverImageUrl());
            blog.setCoverImageUrl(imageUrl);
        }

        blogTagRepository.deleteAllByIdBlogId(blogId);
        saveBlogTags(blog, validTagMap);

        // an edit to a published story is checked again (unchanged text is skipped by hash)
        if (blog.getStatus() == BlogStatus.PUBLISHED) moderationService.requestCheck(blog);
        BlogResponse response = buildResponse(blogRepository.save(blog));
        response.setTags(new ArrayList<>(validTagMap.keySet()));
        cleanUpImagesAfterCommit(blogId.toString(), blog.getContent());
        return response;
    }

    /**
     * Removes content images the saved HTML no longer uses (audit 28/11 M-3). Runs after commit,
     * so a failed save never deletes images the previous version still shows.
     */
    private void cleanUpImagesAfterCommit(String blogId, String content) {
        Runnable cleanUp = () -> storageService.deleteUnreferencedBlogImages(blogId, content);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { cleanUp.run(); }
            });
        } else {
            cleanUp.run();
        }
    }

    public void deleteBlog(UUID blogId, String currentUserId) {
        Blog blog = findOwnedBlog(blogId, currentUserId);

        // Xóa DB
        blogRepository.delete(blog);

        // Xóa toàn bộ ảnh của blog trên S3 (blogs/{blogId}/)
        storageService.deleteBlogFolder(blogId.toString());
    }
    @Transactional
    public BlogResponse publishBlog(UUID blogId, String currentUserId) {
        Blog blog = findOwnedBlog(blogId, currentUserId);
        if (BlogStatus.PUBLISHED.equals(blog.getStatus())) return null;
        // drafts may be saved without a cover, published posts need one
        if (blog.getCoverImageUrl() == null) throw new AppException(ErrorCode.BLOG_COVER_IMAGE_REQUIRED);
        blog.setStatus(BlogStatus.PUBLISHED);
        moderationService.requestCheck(blog);
        blogRepository.save(blog);
        return buildResponse(blog);
    }

    public List<BlogResponse> relatedBlog(Set<String> tags, UUID currentBlogId) {
        Set<String> names = tags.stream().map(TagNames::normalize).filter(TagNames::isValid)
                .collect(Collectors.toSet());
        if (names.isEmpty()) return List.of();
        return blogRepository.findBlogsByTagList(names, currentBlogId, BlogStatus.PUBLISHED)
                .stream()
                .map(blog -> {
                    BlogResponse response = buildResponse(blog);
                    response.setTags(getTagsByBlogId(blog.getId()));
                    response.setLikeCount(blogLikeRepository.countByIdBlogId(blog.getId())); // ✅
                    return response;
                })
                .toList();
    }

    @Transactional
    public BlogResponse toggleLike(UUID blogId, String userId) {
        Blog blog = findVisibleBlog(blogId, userId);
        UUID uid = UUID.fromString(userId);
        int deleted = blogLikeRepository.deleteByIdBlogIdAndIdUserId(blogId, uid);
        if (deleted == 0) {
            blogLikeRepository.likeIfNotExists(blogId, uid);
        }
        BlogResponse response = buildResponse(blog);
        response.setTags(getTagsByBlogId(blogId));
        setLikeInfo(response, blogId, userId);
        return response;
    }

    @Transactional
    public int incrementView(UUID blogId, String currentUserId) {
        Blog blog = findVisibleBlog(blogId, currentUserId);

        // Guest không đăng nhập → không tăng
        if (currentUserId == null) return blog.getViewCount();

        UUID uid = UUID.fromString(currentUserId);

        // Author xem blog của mình → không tăng
        boolean isAuthor = blog.getAuthor().getId().equals(uid);
        if (isAuthor) return blog.getViewCount();

        // Insert view — ON CONFLICT DO NOTHING đảm bảo mỗi user chỉ tăng 1 lần
        int inserted = blogViewRepository.recordViewIfNotExists(blogId, uid);
        if (inserted > 0) {
            blogRepository.incrementViewCount(blogId);
            return blog.getViewCount() + 1;
        }

        return blog.getViewCount();
    }

    public List<BlogResponse> get4BlogViewest(){
        var blog = blogRepository.findTop4ByStatusAndModerationStateNotOrderByViewCountDesc(BlogStatus.PUBLISHED, ModerationState.HIDDEN);
        return blog.stream().map(b -> {
            var response = buildResponse(b);
            setLikeInfo(response, b.getId(), null);
            return response;
        }).toList();
    }

    public List<BlogResponse> getAllBlogPublishByUserId(UUID userId, UUID currentUserId){
        return blogRepository.findByAuthorIdAndStatusAndModerationStateNot(userId, BlogStatus.PUBLISHED, ModerationState.HIDDEN)
                .stream().map(b -> {
                    var response = buildResponse(b, currentUserId);
                    setLikeInfo(response,b.getId(),currentUserId.toString());
                    return response;
                }).toList();
    }

}
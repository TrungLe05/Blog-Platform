package com.example.blogai.blog.dto;

import com.example.blogai.common.validation.ValidImage;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.web.multipart.MultipartFile;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CreateBlogRequest {
    @NotNull(message = "BLOG_TITLE_REQUIRED")
    String title;
    @NotNull(message = "BLOG_CONTENT_REQUIRED")
    String content;

    String summary;

    // optional for drafts; BlogService requires it when publishing
    @ValidImage(maxSizeMB = 5, allowedTypes = {"image/jpeg", "image/png", "image/webp"})
    MultipartFile coverImageUrl;

    @NotNull(message = "BLOG_TAG_REQUIRED")
    Set<String> tags;

}

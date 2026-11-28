package com.example.blogai.blog;

import com.example.blogai.blog.dto.BlogResponse;
import com.example.blogai.blog.dto.CreateBlogRequest;
import com.example.blogai.blog.dto.UpdateBlogRequest;
import com.example.blogai.blog.entity.Blog;

import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface BlogMapper {
    @Mapping(target = "coverImageUrl", ignore = true)
    @Mapping(target = "author", ignore = true)
    Blog toBlog(CreateBlogRequest request);

    @Mapping(target = "author", ignore = true)
    @Mapping(target = "blogStatus", ignore = true)
    @Mapping(target = "blogId", source = "id")
    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "publishedAt", source = "createdAt")
    // author-only: BlogService sets it where the reader is the author
    @Mapping(target = "moderationState", ignore = true)
    BlogResponse toResponse(Blog blog);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "coverImageUrl", ignore = true)
    @Mapping(target = "content", ignore = true)
    void updateBlog(@MappingTarget Blog blog, UpdateBlogRequest request);
}

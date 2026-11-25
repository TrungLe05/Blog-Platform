package com.example.blogai.tag;

import com.example.blogai.tag.dto.AddTagRequest;
import com.example.blogai.tag.dto.TagResponse;
import com.example.blogai.tag.entity.Tag;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TagMapper {
    Tag toTag(AddTagRequest request);
    TagResponse toResponse(Tag tag);

}

package com.example.blogai.tag;

import com.example.blogai.blog.BlogTagRepository;
import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.tag.dto.AddTagRequest;
import com.example.blogai.tag.dto.TagResponse;
import com.example.blogai.tag.dto.TagStatsResponse;
import com.example.blogai.tag.dto.TagSuggestionResponse;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class TagService {

    TagRepository tagRepository;

    TagMapper tagMapper;

    BlogTagRepository blogTagRepository;

    public List<TagResponse> getAllTag(){
        return tagRepository.findAll()
                .stream().map(tagMapper::toResponse).toList();
    }

    /** Admin: adds a curated tag to a group (stored normalized, like every tag). */
    public TagResponse addNewTag(AddTagRequest request){
        String name = TagNames.normalize(request.getTag());
        if (!TagNames.isValid(name)) throw new AppException(ErrorCode.INVALID_TAG);
        if (tagRepository.existsById(name)) throw new AppException(ErrorCode.TAG_EXISTED);

        var tag = tagMapper.toTag(request);
        tag.setTag(name);
        tag.setGroupName(request.getGroupName().trim());
        return tagMapper.toResponse(tagRepository.save(tag));
    }

    /** Autocomplete for the editor's tag field; an empty query returns popular tags. */
    public List<TagSuggestionResponse> suggest(String query, int limit) {
        String q = TagNames.normalize(query);
        int size = Math.clamp(limit, 1, 20);
        return tagRepository.suggest(q, size)
                .stream()
                .map(row -> TagSuggestionResponse.builder()
                        .tag((String) row[0])
                        .groupName((String) row[1])
                        .postCount(((Number) row[2]).longValue())
                        .build())
                .toList();
    }

    public List<TagStatsResponse> getTopTagsByViews(int limit) {
        return blogTagRepository.findTopTagsByViewCount(limit)
                .stream()
                .map(row -> TagStatsResponse.builder()
                        .tag((String) row[0])
                        .count((Long) row[1])
                        .build())
                .toList();
    }

    public List<TagStatsResponse> getTopTagsByLikes(int limit) {
        return blogTagRepository.findTopTagsByLikeCount(limit)
                .stream()
                .map(row -> TagStatsResponse.builder()
                        .tag((String) row[0])
                        .count((Long) row[1])
                        .build())
                .toList();
    }

    public List<TagStatsResponse> getTopGroupsByPostCount(int limit) {
        return blogTagRepository.findTopGroupsByPostCount(limit)
                .stream()
                .map(row -> TagStatsResponse.builder()
                        .tag((String) row[0])
                        .count(((Number) row[1]).longValue())
                        .build())
                .toList();
    }
}

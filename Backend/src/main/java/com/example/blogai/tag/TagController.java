package com.example.blogai.tag;

import org.springframework.security.access.prepost.PreAuthorize;

import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.tag.dto.AddTagRequest;
import com.example.blogai.tag.dto.TagResponse;
import com.example.blogai.tag.dto.TagStatsResponse;
import com.example.blogai.tag.dto.TagSuggestionResponse;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RequestMapping("/tags")
@RestController
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor
public class TagController {

    TagService tagService;

    @GetMapping
    public ApiResponse<List<TagResponse>> getAllTag(){
        return ApiResponse.<List<TagResponse>>builder()
                .result(tagService.getAllTag())
                .build();
    }

    /** Autocomplete while writing: `q` is normalized like a stored tag; empty `q` gives popular tags. */
    @GetMapping("/suggest")
    public ApiResponse<List<TagSuggestionResponse>> suggest(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.<List<TagSuggestionResponse>>builder()
                .result(tagService.suggest(q, limit))
                .build();
    }

    /** Curated tags (with a group) are added by admins: only (audit M-11); writers create free tags by using them on a post. */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ApiResponse<TagResponse> addNewTag(@RequestBody @Valid AddTagRequest request){
        return ApiResponse.<TagResponse>builder()
                .result(tagService.addNewTag(request))
                .build();
    }

    @GetMapping("/top-views")
    public ApiResponse<List<TagStatsResponse>> getTopTagsByViews(
            @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.<List<TagStatsResponse>>builder()
                .result(tagService.getTopTagsByViews(limit))
                .build();
    }

    @GetMapping("/top-likes")
    public ApiResponse<List<TagStatsResponse>> getTopTagsByLikes(
            @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.<List<TagStatsResponse>>builder()
                .result(tagService.getTopTagsByLikes(limit))
                .build();
    }
    @GetMapping("/trending-groups")
    public ApiResponse<List<TagStatsResponse>> getTrendingGroups(
            @RequestParam(defaultValue = "3") int limit) {
        return ApiResponse.<List<TagStatsResponse>>builder()
                .result(tagService.getTopGroupsByPostCount(limit))
                .build();
    }
}

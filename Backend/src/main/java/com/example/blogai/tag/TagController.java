package com.example.blogai.tag;

import org.springframework.security.access.prepost.PreAuthorize;

import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.tag.dto.AddTagRequest;
import com.example.blogai.tag.dto.TagResponse;
import com.example.blogai.tag.dto.TagStatsResponse;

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

    /** Tags are a curated list: only admins may add them (audit M-11). */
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

package com.example.blogai.tag.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
public class TagSuggestionResponse {
    String tag;
    /** null for tags writers added themselves */
    String groupName;
    /** published posts using the tag */
    long postCount;
}

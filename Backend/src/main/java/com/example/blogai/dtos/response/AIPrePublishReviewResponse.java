package com.example.blogai.dtos.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AIPrePublishReviewResponse {
    private CriteriaScore readability;
    private CriteriaScore seo;
    private CriteriaScore engagement;
    private CriteriaScore summaryQuality;
}

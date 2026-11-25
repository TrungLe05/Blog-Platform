package com.example.blogai.dtos.request;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AIPrePublishReviewRequest {
    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private String title;

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private String summary;

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private String content; // HTML từ TipTap

    public String getCleanContent() {
        if (content == null) return "";
        // Strip HTML tags — dùng regex đơn giản vì chỉ cần plain text cho AI đọc,
        // không cần parse HTML chuẩn xác (không dùng để render)
        String noTags = content.replaceAll("<[^>]+>", " ");
        return noTags
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }
}

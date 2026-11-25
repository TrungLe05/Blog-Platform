package com.example.blogai.dtos.request;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AIRewriteRequest {
    @JsonSetter(nulls = Nulls.AS_EMPTY)
    String text;        // đoạn text được bôi đen

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    String instruction; // "improve"|"shorten"|"expand"|"tone:formal"|"tone:casual"|"tone:professional"|"grammar"

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private String fieldType; // "title" | "summary" | "content"
}

package com.example.blogai.chat.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;
import java.time.Instant;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class SeenPayload {
    String userId;
    Instant seenAt;
}

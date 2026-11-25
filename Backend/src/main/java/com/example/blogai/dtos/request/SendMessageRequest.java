package com.example.blogai.dtos.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
@AllArgsConstructor
@NoArgsConstructor
public class SendMessageRequest {
     String content;
     String type;
     String fileUrl;
     String fileName;
     Long fileSize;
}

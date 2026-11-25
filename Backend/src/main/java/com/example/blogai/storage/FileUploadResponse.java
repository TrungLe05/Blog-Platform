package com.example.blogai.storage;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
public class FileUploadResponse {
    String url;
    String fileName;
    Long fileSize;
    String mimeType;
    boolean isImage;
}

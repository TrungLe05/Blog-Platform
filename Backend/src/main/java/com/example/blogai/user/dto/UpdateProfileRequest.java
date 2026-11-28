package com.example.blogai.user.dto;

import com.example.blogai.common.validation.ValidImage;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.web.multipart.MultipartFile;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UpdateProfileRequest {

    /** Optional (an avatar-only update leaves it out), but never blank when sent (audit 28/11 M-4). */
    @Pattern(regexp = "(?s).*\\S.*", message = "FULL_NAME_REQUIRED")
    @Size(max = 50, message = "FULL_NAME_TOO_LONG")
    String fullName;

    @ValidImage(maxSizeMB = 5, allowedTypes = {"image/jpeg", "image/png", "image/webp"})
    MultipartFile avatarUrl;
}

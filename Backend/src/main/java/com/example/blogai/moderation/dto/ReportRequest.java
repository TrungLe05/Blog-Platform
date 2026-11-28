package com.example.blogai.moderation.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** A reader's report (category + optional note) or an author's appeal (note only). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ReportRequest {
    /** Reports: one of the moderation categories, or OTHER. Required for reports (checked in the service). */
    @Pattern(regexp = "HATE|HARASSMENT|SEXUAL|VIOLENCE|SELF_HARM|ILLEGAL|SPAM|PERSONAL_DATA|OTHER",
            message = "INVALID_REQUEST")
    String category;

    @Size(max = 1000, message = "INVALID_REQUEST")
    String note;
}

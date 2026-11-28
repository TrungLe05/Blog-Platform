package com.example.blogai.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** Warn, suspend or reactivate: the reason is shown to the user and kept in the audit log. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AccountActionRequest {
    @NotBlank(message = "REASON_REQUIRED")
    @Size(max = 500, message = "REASON_TOO_LONG")
    String reason;

    /** Suspensions only: number of days, or null for "until lifted". */
    @Min(value = 1, message = "INVALID_REQUEST")
    @Max(value = 3650, message = "INVALID_REQUEST")
    Integer days;
}

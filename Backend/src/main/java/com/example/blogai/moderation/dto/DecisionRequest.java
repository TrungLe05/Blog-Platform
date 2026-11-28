package com.example.blogai.moderation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** An admin's decision on a story: CLEAR (it is fine, show it) or HIDE. Closes its open reports. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DecisionRequest {
    public enum Action { CLEAR, HIDE }

    @NotNull(message = "INVALID_REQUEST")
    Action action;

    /** Shown to the author when the story is hidden; kept in the audit log. */
    @Size(max = 500, message = "REASON_TOO_LONG")
    String note;
}

package com.example.blogai.admin;

import com.example.blogai.admin.entity.AdminAuditLog;
import com.example.blogai.user.entity.User;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Writes the admin audit log (docs/admin-roadmap.md §1.3). Joins the caller's transaction
 * (MANDATORY), so an action and its log line are committed together or not at all.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminAuditService {

    AdminAuditLogRepository repository;
    ObjectMapper json = new ObjectMapper();

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(User admin, String action, String targetType, Object targetId, Map<String, ?> details) {
        repository.save(AdminAuditLog.builder()
                .adminId(admin.getId())
                .action(action)
                .targetType(targetType)
                .targetId(targetId == null ? null : targetId.toString())
                .details(toJson(details))
                .build());
    }

    private String toJson(Map<String, ?> details) {
        if (details == null || details.isEmpty()) return null;
        try {
            return json.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            return details.toString();
        }
    }
}

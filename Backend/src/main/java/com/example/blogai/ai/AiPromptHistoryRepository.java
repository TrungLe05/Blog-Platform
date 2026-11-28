package com.example.blogai.ai;

import com.example.blogai.ai.entity.AiPromptHistory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Saved texts of each prompt, newest first (§2.3). */
public interface AiPromptHistoryRepository extends JpaRepository<AiPromptHistory, UUID> {
    List<AiPromptHistory> findTop30ByKeyOrderByCreatedAtDesc(String key);
}

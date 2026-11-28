package com.example.blogai.ai;

import com.example.blogai.ai.entity.AiPrompt;

import org.springframework.data.jpa.repository.JpaRepository;

/** Admin overrides of prompt guidance (docs/admin-roadmap.md §2.3). */
public interface AiPromptRepository extends JpaRepository<AiPrompt, String> {}

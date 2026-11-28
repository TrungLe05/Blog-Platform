-- Admin-editable AI prompt guidance (docs/admin-roadmap.md §2). The defaults live in code
-- (ai.AiPromptKey); a row here overrides one. The output contract is never stored: code appends it.
CREATE TABLE ai_prompts (
    prompt_key VARCHAR(48) PRIMARY KEY,
    content    TEXT        NOT NULL,
    version    INTEGER     NOT NULL DEFAULT 0,
    updated_by UUID REFERENCES users (id) ON DELETE SET NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- One row per save (and per reset), so any earlier text can be restored.
CREATE TABLE ai_prompt_history (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    prompt_key VARCHAR(48) NOT NULL,
    content    TEXT        NOT NULL,
    updated_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ai_prompt_history_key ON ai_prompt_history (prompt_key, created_at DESC);

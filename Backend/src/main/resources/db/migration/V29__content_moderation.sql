-- AI content moderation and user reports (docs/admin-roadmap.md §3)

-- Separate from blogs.status: a published story can be under review. Public lists leave out HIDDEN.
ALTER TABLE blogs
    ADD COLUMN moderation_state VARCHAR(16) NOT NULL DEFAULT 'NONE',
    -- SHA-256 of the text last checked, so an unchanged story is not sent to the model again
    ADD COLUMN moderated_hash   VARCHAR(64),
    ADD CONSTRAINT chk_blogs_moderation_state
        CHECK (moderation_state IN ('NONE', 'PENDING', 'FLAGGED', 'HIDDEN', 'CLEARED'));
CREATE INDEX idx_blogs_moderation_state ON blogs (moderation_state) WHERE moderation_state <> 'NONE';

CREATE TABLE moderation_reports (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blog_id      UUID        NOT NULL REFERENCES blogs (id) ON DELETE CASCADE,
    source       VARCHAR(16) NOT NULL CHECK (source IN ('AI', 'USER_REPORT', 'APPEAL')),
    verdict      VARCHAR(16) CHECK (verdict IN ('OK', 'REVIEW', 'BLOCK')),
    categories   TEXT,
    confidence   DOUBLE PRECISION,
    evidence     TEXT,
    reason       TEXT,
    model        VARCHAR(64),
    prompt_version INTEGER,
    content_hash VARCHAR(64),
    reporter_id  UUID REFERENCES users (id) ON DELETE SET NULL,
    status       VARCHAR(16) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'RESOLVED')),
    resolved_by  UUID REFERENCES users (id) ON DELETE SET NULL,
    resolution   VARCHAR(16) CHECK (resolution IN ('KEEP', 'HIDE', 'RESTORE')),
    resolution_note TEXT,
    resolved_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_moderation_reports_open ON moderation_reports (status, created_at DESC);
CREATE INDEX idx_moderation_reports_blog ON moderation_reports (blog_id);
-- one report per reader per story
CREATE UNIQUE INDEX uq_moderation_reports_reader
    ON moderation_reports (blog_id, reporter_id) WHERE source = 'USER_REPORT';
CREATE INDEX idx_blogs_created ON blogs (created_at);

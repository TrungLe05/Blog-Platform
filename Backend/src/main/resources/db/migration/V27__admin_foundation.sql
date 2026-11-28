-- ADMIN foundation (docs/admin-roadmap.md §1)

-- Account status. WARNED changes nothing but shows the reason to the user; SUSPENDED blocks every
-- way in (login, refresh, REST, STOMP) until suspended_until (NULL = until an admin lifts it).
ALTER TABLE users
    ADD COLUMN status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN status_reason   TEXT,
    ADD COLUMN suspended_until TIMESTAMPTZ,
    -- JWTs issued at or before this instant are refused, so a suspension ends live sessions at once
    ADD COLUMN tokens_valid_after TIMESTAMPTZ,
    ADD CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'WARNED', 'SUSPENDED'));

-- Every admin action, written in the same transaction as the action. Never updated or deleted.
CREATE TABLE admin_audit_log (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_id    UUID REFERENCES users (id) ON DELETE SET NULL,
    action      VARCHAR(48) NOT NULL,
    target_type VARCHAR(24),
    target_id   VARCHAR(64),
    details     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_admin_audit_log_created ON admin_audit_log (created_at DESC);
CREATE INDEX idx_users_created ON users (created_at);

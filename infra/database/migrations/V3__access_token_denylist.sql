-- ============================================================
-- V3__access_token_denylist.sql
-- Access-token denylist for logout invalidation (extends BaseEntity)
-- ============================================================

-- -----------------------------------------------------------
-- 1. revoked_access_tokens — Authentication aggregate, extends BaseEntity
-- -----------------------------------------------------------
CREATE TABLE revoked_access_tokens (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    jti             VARCHAR(64) NOT NULL,
    user_id         UUID        NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    revoked_at      TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_revoked_access_tokens_jti UNIQUE (jti),
    CONSTRAINT fk_revoked_access_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- -----------------------------------------------------------
-- Indexes for performance & query optimization
-- -----------------------------------------------------------
CREATE INDEX idx_revoked_access_tokens_user_id ON revoked_access_tokens (user_id);
CREATE INDEX idx_revoked_access_tokens_expires_at ON revoked_access_tokens (expires_at);

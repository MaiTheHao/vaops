-- ============================================================
-- V4__unique_refresh_token_hash.sql
-- Unique index on refresh_tokens.token_hash (lookup + reuse detection)
-- ============================================================

-- -----------------------------------------------------------
-- 1. refresh_tokens — drop duplicate token_hash, keep oldest created_at
-- -----------------------------------------------------------
DELETE FROM refresh_tokens a
USING refresh_tokens b
WHERE a.token_hash = b.token_hash
  AND (b.created_at < a.created_at OR (b.created_at = a.created_at AND b.id < a.id));

-- -----------------------------------------------------------
-- Indexes for performance & query optimization
-- -----------------------------------------------------------
CREATE UNIQUE INDEX uq_refresh_tokens_token_hash ON refresh_tokens (token_hash);

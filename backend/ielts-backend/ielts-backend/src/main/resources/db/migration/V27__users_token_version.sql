-- ============================================================
-- IELTS Graph - Self registration and JWT login
-- Migration: V27__users_token_version.sql
-- ============================================================

-- Copied into every JWT ("ver" claim). Raising it (password change or reset) revokes the older tokens.
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;

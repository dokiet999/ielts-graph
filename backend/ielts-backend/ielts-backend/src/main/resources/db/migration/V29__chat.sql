-- ============================================================
-- Migration: V29__chat.sql
-- Purpose: Chatbot (GraphRAG). A conversation belongs to one learner and may be about one graded attempt
--          (context SUBMISSION) or the personalization page; its messages keep what the answer was built from
--          (intent, cited chunks, suggested practice) for the evaluation (Evidence W10).
-- ============================================================

CREATE TABLE chat_conversations (
    id            UUID         PRIMARY KEY,
    user_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    context_type  VARCHAR(16)  NOT NULL CHECK (context_type IN ('GENERAL', 'SUBMISSION', 'PERSONALIZATION')),
    -- The graded attempt of a SUBMISSION conversation
    context_id    UUID         REFERENCES user_submissions (id) ON DELETE SET NULL,
    title         VARCHAR(200),
    created_at    TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_chat_conversations_user ON chat_conversations (user_id, updated_at DESC);

CREATE TABLE chat_messages (
    id               UUID          PRIMARY KEY,
    conversation_id  UUID          NOT NULL REFERENCES chat_conversations (id) ON DELETE CASCADE,
    role             VARCHAR(16)   NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content          TEXT          NOT NULL,
    -- ASSISTANT only: MY_SUBMISSION, KNOWLEDGE, WHAT_TO_PRACTICE, OUT_OF_SCOPE or REFUSED (final test)
    intent           VARCHAR(32),
    citations        JSONB,
    resources        JSONB,
    ai_model         VARCHAR(100),
    prompt_version   VARCHAR(50),
    latency_ms       INTEGER,
    created_at       TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_chat_messages_conversation ON chat_messages (conversation_id, created_at);

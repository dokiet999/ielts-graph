-- Phase 2: Transactional email outbox, notification deduplication key, and exercise deadlines.

ALTER TABLE notifications
    ADD COLUMN dedup_key VARCHAR(200) UNIQUE;

CREATE TABLE email_outbox (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id    UUID         REFERENCES users(id) ON DELETE SET NULL,
    to_email        VARCHAR(255) NOT NULL,
    template        VARCHAR(60)  NOT NULL,
    subject         VARCHAR(255) NOT NULL,
    payload         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED')),
    attempts        INT          NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error      TEXT,
    dedup_key       VARCHAR(200) UNIQUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at         TIMESTAMP
);

CREATE INDEX idx_email_outbox_pending
    ON email_outbox (status, next_attempt_at, created_at)
    WHERE status = 'PENDING';

ALTER TABLE exercises
    ADD COLUMN due_at TIMESTAMP NULL;

CREATE INDEX idx_exercises_due_at
    ON exercises (due_at)
    WHERE due_at IS NOT NULL;

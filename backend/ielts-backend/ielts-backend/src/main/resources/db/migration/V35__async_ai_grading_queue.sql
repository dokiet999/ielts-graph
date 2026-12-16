ALTER TABLE user_submissions
    ADD COLUMN grading_attempts   INT         NOT NULL DEFAULT 0,
    ADD COLUMN next_grade_at      TIMESTAMP   NULL,
    ADD COLUMN grading_started_at TIMESTAMP   NULL,
    ADD COLUMN grading_error_code VARCHAR(60) NULL;

CREATE INDEX idx_user_submissions_pending_grade
    ON user_submissions (status, next_grade_at, submitted_at)
    WHERE status = 'PENDING' AND next_grade_at IS NOT NULL;

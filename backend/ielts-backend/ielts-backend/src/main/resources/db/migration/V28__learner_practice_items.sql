-- ============================================================
-- Migration: V28__learner_practice_items.sql
-- Purpose: "My practice" tab. The practice exercises suggested to a learner (KG Resources with an
--          exercises:<uuid> sql_ref), kept in one list with their status:
--          - added when a Writing/Speaking attempt is graded (source SUBMISSION, one row per recommended
--            Resource of its errors), when the learner saves a suggestion of the personalization page
--            (PERSONALIZATION) or, later, when the chatbot suggests it (CHAT);
--          - DONE once the learner has a graded attempt on the exercise, DISMISSED when the learner hides it.
--          Names and the KG path are copied when the row is written, so the list is read without Neo4j.
-- ============================================================

CREATE TABLE learner_practice_items (
    id                  UUID          PRIMARY KEY,
    user_id             UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    resource_id         VARCHAR(64)   NOT NULL,
    exercise_id         UUID          NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
    skill               VARCHAR(8)    NOT NULL CHECK (skill IN ('SKILL_W', 'SKILL_S')),
    mode                VARCHAR(16)   NOT NULL CHECK (mode IN ('REPAIR', 'BAND_UP', 'TOPIC')),
    kind                VARCHAR(16),
    name_vi             VARCHAR(255),
    name_en             VARCHAR(255),
    -- REPAIR: the error the Resource was suggested for, and the KG path error -> SubSkill -> criterion
    error_type          VARCHAR(64),
    error_name_vi       VARCHAR(255),
    error_name_en       VARCHAR(255),
    sub_skill_id        VARCHAR(64),
    sub_skill_name_vi   VARCHAR(255),
    criterion_id        VARCHAR(64),
    criterion_name_en   VARCHAR(255),
    reason_vi           VARCHAR(500),
    source              VARCHAR(16)   NOT NULL CHECK (source IN ('SUBMISSION', 'PERSONALIZATION', 'CHAT')),
    -- The graded attempt (SUBMISSION) or the chat message (CHAT) that suggested it
    source_ref          UUID,
    status              VARCHAR(16)   NOT NULL DEFAULT 'SUGGESTED'
                                      CHECK (status IN ('SUGGESTED', 'DONE', 'DISMISSED')),
    attempt_count       INTEGER       NOT NULL DEFAULT 0,
    last_submission_id  UUID          REFERENCES user_submissions (id) ON DELETE SET NULL,
    last_percentage     NUMERIC(5, 2),
    created_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    completed_at        TIMESTAMP,
    CONSTRAINT uq_learner_practice_items_resource UNIQUE (user_id, resource_id)
);

CREATE INDEX idx_learner_practice_items_user_status ON learner_practice_items (user_id, status);
CREATE INDEX idx_learner_practice_items_user_exercise ON learner_practice_items (user_id, exercise_id);

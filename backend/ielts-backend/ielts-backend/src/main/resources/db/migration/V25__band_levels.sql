-- ============================================================
-- Migration: V25__band_levels.sql
-- Purpose: Courses by band. A section can cover a band range (sections.band_min/band_max, NULL for
--          introduction and mock-test sections). The learner can set a target for every skill and an
--          overall target (skill_type OVERALL); Writing/Speaking targets keep ranking the weaknesses (V18).
-- ============================================================

ALTER TABLE sections ADD COLUMN band_min NUMERIC(2, 1);
ALTER TABLE sections ADD COLUMN band_max NUMERIC(2, 1);
ALTER TABLE sections ADD CONSTRAINT chk_sections_band
    CHECK ((band_min IS NULL AND band_max IS NULL)
        OR (band_min BETWEEN 0 AND 9 AND band_max BETWEEN 0 AND 9 AND band_min <= band_max));

ALTER TABLE learner_target_band DROP CONSTRAINT IF EXISTS learner_target_band_skill_type_check;
ALTER TABLE learner_target_band ADD CONSTRAINT learner_target_band_skill_type_check
    CHECK (skill_type IN ('OVERALL', 'READING', 'LISTENING', 'WRITING', 'SPEAKING'));

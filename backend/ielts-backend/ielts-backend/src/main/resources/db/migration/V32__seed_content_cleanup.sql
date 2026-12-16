-- ============================================================
-- IELTS Graph - Clean-up of seed content shown to learners
-- Migration: V32__seed_content_cleanup.sql
-- 1. The V10 Writing Task 2 prompts were titled with their id in the dev split ("Dev w2_003").
--    They get a title from their topic; the ids do not change, so scripts that map w2_* to an exercise id
--    keep working.
-- 2. The V5 listening sample pointed to a placeholder audio URL that does not exist (404). Like the other
--    listening exercises without a recording, it now has no audio URL and the player reads the transcript
--    aloud with the browser's speech synthesis.
-- ============================================================

UPDATE exercises AS e
SET title = v.title
FROM (VALUES
    ('40000000-0000-0000-0000-000000000001'::uuid, 'IELTS Writing Task 2 - Moving from the Countryside to Cities'),
    ('40000000-0000-0000-0000-000000000002'::uuid, 'IELTS Writing Task 2 - Legalising Euthanasia'),
    ('40000000-0000-0000-0000-000000000003'::uuid, 'IELTS Writing Task 2 - Young People Living Alone'),
    ('40000000-0000-0000-0000-000000000004'::uuid, 'IELTS Writing Task 2 - Imported or Local Food'),
    ('40000000-0000-0000-0000-000000000005'::uuid, 'IELTS Writing Task 2 - Richer but Less Happy Young People'),
    ('40000000-0000-0000-0000-000000000006'::uuid, 'IELTS Writing Task 2 - Lack of Sleep'),
    ('40000000-0000-0000-0000-000000000007'::uuid, 'IELTS Writing Task 2 - Freshwater Shortage'),
    ('40000000-0000-0000-0000-000000000008'::uuid, 'IELTS Writing Task 2 - Children''s Free Time Activities'),
    ('40000000-0000-0000-0000-000000000009'::uuid, 'IELTS Writing Task 2 - Holidays at Home or Abroad'),
    ('40000000-0000-0000-0000-000000000010'::uuid, 'IELTS Writing Task 2 - Online Shopping'),
    ('40000000-0000-0000-0000-000000000011'::uuid, 'IELTS Writing Task 2 - Falling Birth Rates'),
    ('40000000-0000-0000-0000-000000000012'::uuid, 'IELTS Writing Task 2 - An Ageing Population'),
    ('40000000-0000-0000-0000-000000000013'::uuid, 'IELTS Writing Task 2 - Replacing Old Buildings'),
    ('40000000-0000-0000-0000-000000000014'::uuid, 'IELTS Writing Task 2 - What Makes a Good Manager'),
    ('40000000-0000-0000-0000-000000000015'::uuid, 'IELTS Writing Task 2 - Plastics and Chemicals'),
    ('40000000-0000-0000-0000-000000000016'::uuid, 'IELTS Writing Task 2 - Young People in Government')
) AS v(id, title)
WHERE e.id = v.id AND e.title LIKE 'IELTS Writing Task 2 - Dev %';

UPDATE exercises
SET audio_url = NULL
WHERE id = 'ad96d65b-5c3a-5057-9e9c-39bb9f76d4ee'
  AND audio_url = 'https://example.com/audio/listening-01.mp3';

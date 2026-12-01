-- ============================================================
-- IELTS Graph - Flashcards, SM-2 Progress, and AI Vocabulary Decks
-- Migration: V23__add_flashcards.sql
-- ============================================================

CREATE TABLE flashcard_decks (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    lesson_id       UUID REFERENCES lessons (id) ON DELETE CASCADE,
    owner_user_id   UUID REFERENCES users (id) ON DELETE CASCADE,
    deck_type       VARCHAR(20)  NOT NULL DEFAULT 'COURSE' CHECK (deck_type IN ('COURSE', 'PERSONAL')),
    title           VARCHAR(255) NOT NULL,
    description     TEXT,
    topic_tag       VARCHAR(120),
    target_band     VARCHAR(20),
    ai_generated    BOOLEAN      NOT NULL DEFAULT FALSE,
    ordering        INT          NOT NULL DEFAULT 0,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_flashcard_deck_owner CHECK (
        (deck_type = 'COURSE' AND lesson_id IS NOT NULL AND owner_user_id IS NULL)
        OR (deck_type = 'PERSONAL' AND owner_user_id IS NOT NULL)
    )
);

CREATE INDEX idx_flashcard_decks_lesson_id ON flashcard_decks (lesson_id);
CREATE INDEX idx_flashcard_decks_owner_user_id ON flashcard_decks (owner_user_id);

CREATE TABLE flashcards (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    deck_id          UUID         NOT NULL REFERENCES flashcard_decks (id) ON DELETE CASCADE,
    term             VARCHAR(255) NOT NULL,
    phonetic         VARCHAR(100),
    part_of_speech   VARCHAR(50),
    definition_vi    TEXT         NOT NULL,
    definition_en    TEXT,
    example_sentence TEXT,
    collocations     JSONB        NOT NULL DEFAULT '[]'::jsonb,
    synonyms         JSONB        NOT NULL DEFAULT '[]'::jsonb,
    band_level       VARCHAR(20),
    audio_url        VARCHAR(512),
    ordering         INT          NOT NULL DEFAULT 0,
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_flashcards_deck_id ON flashcards (deck_id);

CREATE TABLE user_flashcard_progress (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id          UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    card_id          UUID          NOT NULL REFERENCES flashcards (id) ON DELETE CASCADE,
    status           VARCHAR(20)   NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW', 'LEARNING', 'REVIEWING', 'MASTERED')),
    ease_factor      NUMERIC(4, 2) NOT NULL DEFAULT 2.50,
    interval_days    INT           NOT NULL DEFAULT 0,
    repetitions      INT           NOT NULL DEFAULT 0,
    lapses           INT           NOT NULL DEFAULT 0,
    last_reviewed_at TIMESTAMP,
    next_review_at   TIMESTAMP,
    created_at       TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_user_flashcard_progress UNIQUE (user_id, card_id)
);

CREATE INDEX idx_user_flashcard_progress_due ON user_flashcard_progress (user_id, next_review_at);

CREATE TABLE user_deck_progress (
    id                   UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id              UUID      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    deck_id              UUID      NOT NULL REFERENCES flashcard_decks (id) ON DELETE CASCADE,
    learned_cards        INT       NOT NULL DEFAULT 0,
    mastered_cards       INT       NOT NULL DEFAULT 0,
    total_cards_snapshot INT       NOT NULL DEFAULT 0,
    completed_at         TIMESTAMP,
    last_studied_at      TIMESTAMP,
    created_at           TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_user_deck_progress UNIQUE (user_id, deck_id)
);

CREATE INDEX idx_user_deck_progress_user_deck ON user_deck_progress (user_id, deck_id);

CREATE TABLE user_flashcard_review_logs (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    card_id     UUID        NOT NULL REFERENCES flashcards (id) ON DELETE CASCADE,
    deck_id     UUID        NOT NULL REFERENCES flashcard_decks (id) ON DELETE CASCADE,
    rating      VARCHAR(10) NOT NULL CHECK (rating IN ('AGAIN', 'HARD', 'GOOD', 'EASY')),
    reviewed_at TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_user_flashcard_review_logs_user_date ON user_flashcard_review_logs (user_id, reviewed_at);

DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'flashcard_decks', 'flashcards', 'user_flashcard_progress', 'user_deck_progress'
    ]
    LOOP
        EXECUTE format(
            'CREATE TRIGGER trg_%s_updated_at
             BEFORE UPDATE ON %I
             FOR EACH ROW EXECUTE FUNCTION trigger_set_updated_at();',
            tbl, tbl
        );
    END LOOP;
END;
$$;

-- ============================================================
-- Seed sample IELTS flashcard decks for demo Reading & Listening courses
-- ============================================================
INSERT INTO flashcard_decks (id, lesson_id, owner_user_id, deck_type, title, description, topic_tag, target_band, ai_generated, ordering, is_active)
VALUES
    ('50000000-0000-0000-0000-000000000112', '30000000-0000-0000-0000-000000000112', NULL, 'COURSE',
     'Academic Reading: Urban Farming Vocabulary',
     'Key academic words and collocations from the Farming in the Sky reading passage.',
     'Environment & Agriculture', '6.5', TRUE, 1, TRUE),
    ('50000000-0000-0000-0000-000000000211', '30000000-0000-0000-0000-000000000211', NULL, 'COURSE',
     'Listening Part 1: Accommodation & Booking Essentials',
     'High-frequency terms frequently tested in Listening Part 1 form completion.',
     'Daily Life & Accommodation', '6.0', FALSE, 1, TRUE);

INSERT INTO flashcards (id, deck_id, term, phonetic, part_of_speech, definition_vi, definition_en, example_sentence, collocations, synonyms, band_level, ordering)
VALUES
    ('51000000-0000-0000-0000-000000000101', '50000000-0000-0000-0000-000000000112',
     'vertical farming', '/ˈvɜː.tɪ.kəl ˈfɑː.mɪŋ/', 'noun',
     'nông nghiệp thẳng đứng (trồng trọt theo tầng trong nhà)',
     'The practice of growing crops in vertically stacked layers indoors.',
     'Vertical farming allows cities to produce fresh vegetables all year round.',
     '["indoor vertical farming", "vertical farming facility"]'::jsonb,
     '["stacked agriculture", "multi-layer farming"]'::jsonb,
     '6.5', 1),
    ('51000000-0000-0000-0000-000000000102', '50000000-0000-0000-0000-000000000112',
     'arable', '/ˈær.ə.bəl/', 'adjective',
     'có thể trồng trọt, canh tác được',
     'Suitable for growing crops.',
     'Rapid urbanization has significantly reduced the amount of arable land.',
     '["arable land", "arable farming"]'::jsonb,
     '["cultivable", "fertile"]'::jsonb,
     '7.0', 2),
    ('51000000-0000-0000-0000-000000000103', '50000000-0000-0000-0000-000000000112',
     'yield', '/jiːld/', 'noun / verb',
     'sản lượng, năng suất; mang lại (kết quả, thu hoạch)',
     'The amount of agricultural produce harvested, or to produce a result.',
     'Controlled environments can triple crop yields compared with open fields.',
     '["crop yield", "high-yield varieties"]'::jsonb,
     '["output", "harvest"]'::jsonb,
     '6.5', 3),
    ('51000000-0000-0000-0000-000000000104', '50000000-0000-0000-0000-000000000112',
     'mitigate', '/ˈmɪt.ɪ.ɡeɪt/', 'verb',
     'giảm nhẹ, làm dịu bớt (tác động xấu)',
     'To make something harmful, unpleasant, or bad less severe.',
     'Local food production helps mitigate transport emissions.',
     '["mitigate the impact", "mitigate climate risks"]'::jsonb,
     '["alleviate", "reduce"]'::jsonb,
     '7.5', 4),
    ('51000000-0000-0000-0000-000000000105', '50000000-0000-0000-0000-000000000112',
     'hydroponic', '/ˌhaɪ.drəˈpɒn.ɪk/', 'adjective',
     'thuộc phương pháp thủy canh (trồng cây trong dung dịch dinh dưỡng)',
     'Relating to growing plants in nutrient-rich water without soil.',
     'Hydroponic systems consume up to 90 percent less water than traditional farms.',
     '["hydroponic system", "hydroponic crops"]'::jsonb,
     '["soil-free", "water-based cultivation"]'::jsonb,
     '7.0', 5),
    ('51000000-0000-0000-0000-000000000106', '50000000-0000-0000-0000-000000000112',
     'feasible', '/ˈfiː.zə.bəl/', 'adjective',
     'khả thi, có thể thực hiện được',
     'Possible and practical to do easily or conveniently.',
     'High energy costs make skyscraper farms less economically feasible.',
     '["economically feasible", "technically feasible"]'::jsonb,
     '["viable", "achievable"]'::jsonb,
     '6.5', 6),

    ('51000000-0000-0000-0000-000000000201', '50000000-0000-0000-0000-000000000211',
     'deposit', '/dɪˈpɒz.ɪt/', 'noun',
     'tiền đặt cọc',
     'A sum of money paid upfront as security or part payment.',
     'Tenants are required to pay a refundable deposit before moving in.',
     '["security deposit", "refundable deposit"]'::jsonb,
     '["down payment", "retainer"]'::jsonb,
     '5.5', 1),
    ('51000000-0000-0000-0000-000000000202', '50000000-0000-0000-0000-000000000211',
     'vacancy', '/ˈveɪ.kən.si/', 'noun',
     'phòng trống, vị trí còn trống',
     'An unoccupied room, apartment, or job position.',
     'Please call the reception desk to check whether there is a vacancy.',
     '["room vacancy", "no vacancies"]'::jsonb,
     '["opening", "availability"]'::jsonb,
     '6.0', 2),
    ('51000000-0000-0000-0000-000000000203', '50000000-0000-0000-0000-000000000211',
     'itinerary', '/aɪˈtɪn.ər.ər.i/', 'noun',
     'lịch trình, hành trình chuyến đi',
     'A planned route or schedule of a journey.',
     'The travel agent emailed the updated itinerary to all participants.',
     '["travel itinerary", "flexible itinerary"]'::jsonb,
     '["schedule", "timetable"]'::jsonb,
     '6.5', 3),
    ('51000000-0000-0000-0000-000000000204', '50000000-0000-0000-0000-000000000211',
     'compulsory', '/kəmˈpʌl.sər.i/', 'adjective',
     'bắt buộc',
     'Required by law or a rule; obligatory.',
     'Safety orientation is compulsory for all new club members.',
     '["compulsory fee", "compulsory attendance"]'::jsonb,
     '["mandatory", "obligatory"]'::jsonb,
     '6.0', 4),
    ('51000000-0000-0000-0000-000000000205', '50000000-0000-0000-0000-000000000211',
     'inquiry', '/ɪnˈkwaɪə.ri/', 'noun',
     'câu hỏi, yêu cầu tìm hiểu thông tin',
     'A request for information about something.',
     'You can submit your inquiry using the online registration form.',
     '["general inquiry", "make an inquiry"]'::jsonb,
     '["query", "question"]'::jsonb,
     '5.5', 5);


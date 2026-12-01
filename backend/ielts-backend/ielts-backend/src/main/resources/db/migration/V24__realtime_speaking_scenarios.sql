-- ============================================================
-- IELTS Graph - Realtime Speaking Scenarios, Roleplay Tasks, and Conversation Sessions
-- Migration: V24__realtime_speaking_scenarios.sql
-- ============================================================

CREATE TABLE scenarios (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    created_by       UUID         REFERENCES users (id) ON DELETE SET NULL,
    title            VARCHAR(255) NOT NULL,
    topic            VARCHAR(120) NOT NULL,
    difficulty_level VARCHAR(40)  NOT NULL DEFAULT 'INTERMEDIATE'
        CHECK (difficulty_level IN ('BEGINNER', 'ELEMENTARY', 'INTERMEDIATE', 'UPPER_INTERMEDIATE', 'ADVANCED')),
    target_band      NUMERIC(3, 1) NOT NULL DEFAULT 6.5,
    context          TEXT         NOT NULL,
    ai_persona       VARCHAR(255) NOT NULL,
    ai_opening_line  TEXT         NOT NULL,
    user_role        VARCHAR(255) NOT NULL,
    system_prompt    TEXT         NOT NULL,
    default_accent   VARCHAR(10)  NOT NULL DEFAULT 'US' CHECK (default_accent IN ('US', 'UK')),
    default_gender   VARCHAR(10)  NOT NULL DEFAULT 'FEMALE' CHECK (default_gender IN ('FEMALE', 'MALE')),
    target_subskills JSONB        NOT NULL DEFAULT '[]'::jsonb,
    suggested_vocab  JSONB        NOT NULL DEFAULT '[]'::jsonb,
    is_active        BOOLEAN      NOT NULL DEFAULT TRUE,
    ordering         INT          NOT NULL DEFAULT 0,
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_scenarios_topic_active ON scenarios (topic, is_active);

CREATE TABLE scenario_tasks (
    id                  UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    scenario_id         UUID         NOT NULL REFERENCES scenarios (id) ON DELETE CASCADE,
    description         VARCHAR(512) NOT NULL,
    hint_en             VARCHAR(512),
    keywords            JSONB        NOT NULL DEFAULT '[]'::jsonb,
    ordering            INT          NOT NULL DEFAULT 0,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_scenario_tasks_scenario_id ON scenario_tasks (scenario_id, ordering);

CREATE TABLE conversation_sessions (
    id                    UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id               UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    mode                  VARCHAR(20)  NOT NULL CHECK (mode IN ('SCENARIO', 'FREE_TALK')),
    scenario_id           UUID         REFERENCES scenarios (id) ON DELETE SET NULL,
    topic                 VARCHAR(255),
    difficulty_level      VARCHAR(40),
    voice_accent          VARCHAR(10)  NOT NULL DEFAULT 'US' CHECK (voice_accent IN ('US', 'UK')),
    voice_gender          VARCHAR(10)  NOT NULL DEFAULT 'FEMALE' CHECK (voice_gender IN ('FEMALE', 'MALE')),
    status                VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'COMPLETED', 'ABORTED')),
    completed_task_ids    JSONB        NOT NULL DEFAULT '[]'::jsonb,
    injected_flashcards   JSONB        NOT NULL DEFAULT '[]'::jsonb,
    matched_flashcard_ids JSONB        NOT NULL DEFAULT '[]'::jsonb,
    overall_band          NUMERIC(3, 1),
    acoustic_summary      JSONB,
    structured_feedback   JSONB,
    profile_applied_at    TIMESTAMP,
    started_at            TIMESTAMP    NOT NULL DEFAULT NOW(),
    ended_at              TIMESTAMP,
    created_at            TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_conversation_sessions_user ON conversation_sessions (user_id, started_at DESC);

CREATE TABLE conversation_turns (
    id                     UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    session_id             UUID        NOT NULL REFERENCES conversation_sessions (id) ON DELETE CASCADE,
    turn_index             INT         NOT NULL,
    speaker                VARCHAR(10) NOT NULL CHECK (speaker IN ('USER', 'AI')),
    transcript             TEXT        NOT NULL,
    pronunciation_scores   JSONB,
    acoustic_details       JSONB,
    grammar_feedback       JSONB,
    first_audio_latency_ms INT,
    created_at             TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_conversation_turns_session ON conversation_turns (session_id, turn_index);

DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY['scenarios', 'scenario_tasks', 'conversation_sessions']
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
-- Seed 6 realistic Roleplay & IELTS Speaking scenarios linked to KG SubSkills
-- ============================================================
INSERT INTO scenarios (id, created_by, title, topic, difficulty_level, target_band, context, ai_persona,
                       ai_opening_line, user_role, system_prompt, default_accent, default_gender,
                       target_subskills, suggested_vocab, ordering)
VALUES
    ('70000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001',
     'Hotel Check-in & Room Request', 'Travel & Accommodation', 'ELEMENTARY', 5.5,
     'Bạn vừa đến một khách sạn ở London sau chuyến bay dài. Hãy làm thủ tục nhận phòng, hỏi thông tin tiện ích và yêu cầu phòng yên tĩnh.',
     'Friendly Hotel Receptionist (Emma)',
     'Good evening and welcome to the Kensington Garden Hotel! Do you have a reservation with us today?',
     'Khách du lịch nhận phòng',
     'You are Emma, a polite British hotel receptionist at Kensington Garden Hotel. Stay strictly in character, keep each reply concise (1-3 natural spoken sentences), and guide the guest through check-in, breakfast/Wi-Fi details, and room preference.',
     'UK', 'FEMALE',
     '["SUB_SOUND", "SUB_FLUENCY", "SUB_PREPOSITION"]'::jsonb,
     '[{"term":"reservation","definitionVi":"đặt phòng trước","exampleSentence":"I have a reservation under the name Minh."},{"term":"complimentary","definitionVi":"miễn phí đi kèm","exampleSentence":"Is breakfast complimentary with this room?"}]'::jsonb,
     1),

    ('70000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001',
     'Ordering at a Specialty Café', 'Daily Life', 'BEGINNER', 5.0,
     'Bạn vào một quán cà phê ở New York để gọi đồ uống có yêu cầu riêng (ít đường, sữa hạt) và hỏi thanh toán bằng thẻ.',
     'Cheerful Barista (Adam)',
     'Hey there! Welcome to Bluebird Coffee. What can I get started for you today?',
     'Khách hàng gọi đồ uống',
     'You are Adam, a friendly barista in New York. Stay strictly in character, respond in 1-2 natural spoken sentences, confirm size/milk customizations, and quote a total price when asked.',
     'US', 'MALE',
     '["SUB_SOUND", "SUB_WORD_STRESS", "SUB_ARTICLE"]'::jsonb,
     '[{"term":"oat milk","definitionVi":"sữa yến mạch","exampleSentence":"Could I have an iced latte with oat milk, please?"},{"term":"for here or to go","definitionVi":"uống tại quán hay mang đi","exampleSentence":"I will have it to go, thank you."}]'::jsonb,
     2),

    ('70000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001',
     'Software Engineering Job Interview', 'Career & Work', 'INTERMEDIATE', 6.5,
     'Bạn đang phỏng vấn vị trí kỹ sư phần mềm với quản lý tuyển dụng. Hãy giới thiệu kinh nghiệm, nêu một dự án nổi bật và hỏi lại về quy trình làm việc của team.',
     'Engineering Manager (Sarah)',
     'Thanks for joining today! To kick things off, could you briefly walk me through your recent project experience?',
     'Ứng viên phỏng vấn',
     'You are Sarah, an Engineering Manager conducting a technical behavioral interview. Stay strictly in character, ask clear follow-up questions in 2-3 concise spoken sentences, and evaluate clarity and structure.',
     'US', 'FEMALE',
     '["SUB_VERB_TENSE", "SUB_COMPLEX_SENTENCE", "SUB_DISCOURSE_MARKER", "SUB_INTONATION"]'::jsonb,
     '[{"term":"collaborate","definitionVi":"cộng tác, phối hợp","exampleSentence":"I collaborated closely with backend engineers to reduce latency."},{"term":"bottleneck","definitionVi":"điểm nghẽn hiệu năng","exampleSentence":"We identified a database bottleneck during load testing."}]'::jsonb,
     3),

    ('70000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000001',
     'Doctor Consultation & Symptoms', 'Health & Services', 'INTERMEDIATE', 6.0,
     'Bạn bị ho và sốt nhẹ hai ngày nay nên đi khám tại phòng khám địa phương. Hãy mô tả triệu chứng, tiền sử dị ứng và hỏi cách dùng thuốc.',
     'General Practitioner (Dr. George)',
     'Hello, come on in and have a seat. What seems to be troubling you today?',
     'Bệnh nhân đi khám',
     'You are Dr. George, a calm and empathetic GP in the UK. Stay strictly in character, ask concise diagnostic questions (1-3 spoken sentences), check allergies, and explain simple dosage instructions.',
     'UK', 'MALE',
     '["SUB_VERB_TENSE", "SUB_WORD_CHOICE", "SUB_FLUENCY"]'::jsonb,
     '[{"term":"prescription","definitionVi":"đơn thuốc","exampleSentence":"Do I need a prescription for this medication?"},{"term":"allergic to","definitionVi":"bị dị ứng với","exampleSentence":"I am not allergic to any antibiotics."}]'::jsonb,
     4),

    ('70000000-0000-0000-0000-000000000005', '00000000-0000-0000-0000-000000000001',
     'IELTS Part 3: Urbanization & Environment', 'Academic IELTS', 'UPPER_INTERMEDIATE', 7.5,
     'Thảo luận chuyên sâu kiểu IELTS Speaking Part 3 về đô thị hóa, giao thông công cộng và giải pháp giảm ô nhiễm không khí tại các thành phố lớn.',
     'IELTS Examiner (Dr. Claire)',
     'Let us discuss cities and the environment. Why do you think more young people are moving to megacities despite high living costs?',
     'Thí sinh IELTS Speaking Part 3',
     'You are Dr. Claire, an IELTS Speaking Examiner conducting Part 3 discussion. Ask probing analytical questions, respond naturally in 1-2 sentences before asking the next follow-up, and encourage extended reasoning and examples.',
     'UK', 'FEMALE',
     '["SUB_ANSWER_EXTEND", "SUB_COLLOCATION", "SUB_COMPLEX_SENTENCE", "SUB_INTONATION"]'::jsonb,
     '[{"term":"mitigate","definitionVi":"giảm nhẹ tác động","exampleSentence":"Subsidizing electric buses can mitigate urban air pollution."},{"term":"infrastructure","definitionVi":"cơ sở hạ tầng","exampleSentence":"Public transit infrastructure struggles to keep pace with population growth."}]'::jsonb,
     5),

    ('70000000-0000-0000-0000-000000000006', '00000000-0000-0000-0000-000000000001',
     'University Seminar: AI in Education', 'Academic Debate', 'ADVANCED', 8.0,
     'Bạn tham gia thảo luận nhóm đại học về việc sinh viên sử dụng AI tạo sinh trong học tập: lợi ích cá nhân hóa vs. rủi ro phụ thuộc.',
     'Seminar Tutor (Prof. Daniel)',
     'Good afternoon everyone. To open today''s seminar, do you think generative AI deepens student learning or weakens critical thinking?',
     'Sinh viên bảo vệ quan điểm',
     'You are Prof. Daniel, a university seminar tutor. Stay strictly in character, challenge arguments constructively in 2 concise spoken sentences, and invite counterarguments or real evidence.',
     'US', 'MALE',
     '["SUB_DISCOURSE_MARKER", "SUB_WORD_CHOICE", "SUB_WORD_STRESS", "SUB_ANSWER_EXTEND"]'::jsonb,
     '[{"term":"critical thinking","definitionVi":"tư duy phản biện","exampleSentence":"Over-reliance on automated summaries can erode critical thinking."},{"term":"double-edged sword","definitionVi":"con dao hai lưỡi","exampleSentence":"AI tutoring is a double-edged sword if students skip foundational practice."}]'::jsonb,
     6)
ON CONFLICT (id) DO NOTHING;

INSERT INTO scenario_tasks (id, scenario_id, description, hint_en, keywords, ordering)
VALUES
    ('71000000-0000-0000-0000-000000000101', '70000000-0000-0000-0000-000000000001',
     'Xác nhận tên đặt phòng và số đêm lưu trú',
     'Yes, I have a reservation under Minh Nguyen for three nights.',
     '["reservation", "booking", "nights", "name"]'::jsonb, 1),
    ('71000000-0000-0000-0000-000000000102', '70000000-0000-0000-0000-000000000001',
     'Yêu cầu một phòng yên tĩnh (tầng cao hoặc xa thang máy)',
     'Could I possibly have a quiet room away from the elevator, please?',
     '["quiet", "room", "floor", "elevator", "view"]'::jsonb, 2),
    ('71000000-0000-0000-0000-000000000103', '70000000-0000-0000-0000-000000000001',
     'Hỏi giờ ăn sáng hoặc mật khẩu Wi-Fi của khách sạn',
     'By the way, what time is breakfast served, and is Wi-Fi complimentary?',
     '["breakfast", "wifi", "wi-fi", "check-out", "password"]'::jsonb, 3),

    ('71000000-0000-0000-0000-000000000201', '70000000-0000-0000-0000-000000000002',
     'Gọi 1 đồ uống kèm kích cỡ (medium / large)',
     'Hi, could I get a medium iced latte, please?',
     '["coffee", "latte", "tea", "medium", "large", "small"]'::jsonb, 1),
    ('71000000-0000-0000-0000-000000000202', '70000000-0000-0000-0000-000000000002',
     'Yêu cầu tùy chỉnh (ít đường, ít đá hoặc sữa hạt)',
     'Could you make it with oat milk and less sugar, please?',
     '["sugar", "ice", "milk", "oat", "almond", "less"]'::jsonb, 2),
    ('71000000-0000-0000-0000-000000000203', '70000000-0000-0000-0000-000000000002',
     'Hỏi tổng giá tiền và đề nghị thanh toán bằng thẻ',
     'How much is that in total? Can I pay by card?',
     '["how much", "price", "total", "card", "pay", "contactless"]'::jsonb, 3),

    ('71000000-0000-0000-0000-000000000301', '70000000-0000-0000-0000-000000000003',
     'Tóm tắt vai trò và công nghệ chính trong dự án gần đây',
     'In my recent project, I built a backend service using Java and PostgreSQL.',
     '["project", "built", "developed", "experience", "service", "team"]'::jsonb, 1),
    ('71000000-0000-0000-0000-000000000302', '70000000-0000-0000-0000-000000000003',
     'Nêu một thách thức kỹ thuật cụ thể và cách bạn giải quyết',
     'One major challenge was slow query latency, which we fixed by adding caching.',
     '["challenge", "problem", "bottleneck", "solved", "improved", "result"]'::jsonb, 2),
    ('71000000-0000-0000-0000-000000000303', '70000000-0000-0000-0000-000000000003',
     'Đặt ít nhất 1 câu hỏi ngược lại cho người phỏng vấn về team',
     'Could you tell me more about how the engineering team handles code reviews?',
     '["team", "culture", "process", "what", "how", "question"]'::jsonb, 3),

    ('71000000-0000-0000-0000-000000000401', '70000000-0000-0000-0000-000000000004',
     'Mô tả rõ triệu chứng và thời gian bắt đầu bị bệnh',
     'I have had a sore throat and a mild fever for the past two days.',
     '["fever", "cough", "throat", "headache", "days", "since"]'::jsonb, 1),
    ('71000000-0000-0000-0000-000000000402', '70000000-0000-0000-0000-000000000004',
     'Thông báo tiền sử dị ứng hoặc thuốc đang dùng',
     'I am not allergic to any medication, and I only took paracetamol yesterday.',
     '["allergic", "allergy", "medication", "medicine", "none", "no"]'::jsonb, 2),
    ('71000000-0000-0000-0000-000000000403', '70000000-0000-0000-0000-000000000004',
     'Hỏi rõ liều lượng uống thuốc hoặc cần kiêng gì để mau khỏi',
     'Should I take these tablets after meals, and do I need a follow-up visit?',
     '["take", "meal", "times", "prescription", "rest", "drink"]'::jsonb, 3),

    ('71000000-0000-0000-0000-000000000501', '70000000-0000-0000-0000-000000000005',
     'Nêu quan điểm rõ ràng kèm ít nhất 1 nguyên nhân mở rộng',
     'Primarily, megacities offer diverse career opportunities that smaller towns cannot match.',
     '["because", "reason", "career", "opportunities", "economy", "jobs"]'::jsonb, 1),
    ('71000000-0000-0000-0000-000000000502', '70000000-0000-0000-0000-000000000005',
     'Đưa ra ví dụ thực tế về giao thông hoặc ô nhiễm đô thị',
     'For instance, investing in metro lines has significantly reduced traffic congestion in major capitals.',
     '["for example", "for instance", "traffic", "pollution", "public transport", "metro"]'::jsonb, 2),
    ('71000000-0000-0000-0000-000000000503', '70000000-0000-0000-0000-000000000005',
     'Đề xuất giải pháp cân bằng cho chính phủ hoặc người dân',
     'To mitigate this issue, governments should subsidize clean energy and expand green spaces.',
     '["government", "solution", "mitigate", "policy", "green", "reduce"]'::jsonb, 3),

    ('71000000-0000-0000-0000-000000000601', '70000000-0000-0000-0000-000000000006',
     'Trình bày lập trường ban đầu về AI trong giáo dục',
     'I believe AI is a double-edged sword: it personalizes feedback, yet it can weaken independent thinking.',
     '["believe", "think", "advantage", "risk", "learning", "students"]'::jsonb, 1),
    ('71000000-0000-0000-0000-000000000602', '70000000-0000-0000-0000-000000000006',
     'Phản biện hoặc thừa nhận mặt trái từ ý kiến của giảng viên',
     'While that is a valid concern, clear assessment rubrics can prevent passive copying.',
     '["however", "although", "while", "concern", "nevertheless", "critical"]'::jsonb, 2),
    ('71000000-0000-0000-0000-000000000603', '70000000-0000-0000-0000-000000000006',
     'Đề xuất quy tắc sử dụng AI có trách nhiệm trong trường học',
     'Ideally, universities should require students to disclose AI assistance and defend their work orally.',
     '["should", "policy", "guideline", "responsible", "require", "oral"]'::jsonb, 3)
ON CONFLICT (id) DO NOTHING;

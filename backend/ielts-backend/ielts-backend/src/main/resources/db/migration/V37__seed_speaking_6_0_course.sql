-- ============================================================
-- IELTS Graph - "IELTS Speaking Aim 6.0 - Lộ trình 5 Chặng"
-- Migration: V37__seed_speaking_6_0_course.sql
-- Seeds 1 published APPROVED Speaking course with:
--   - 5 sequential sections (band_min/band_max NULL so BandCoursesTest stays at 20 band-tiered sections)
--   - 17 video lessons using Cloudflare R2 sample URLs (IELTS_Speaking_Part_01.mp4 .. _17.mp4)
--   - 10 PRACTICE Speaking exercises (2 per section)
--   - 1 FINAL_TEST Speaking exercise attached to the final lesson of Chapter 5
--   - 11 question_groups + 11 questions (1 per exercise) so progress & counts work out of the box
-- No enrollments are inserted so CourseLessonControllerTest/LearningProgressControllerTest counts stay unchanged
-- and learners can preview Lesson 1 and enroll on the UI.
-- ============================================================

-- 1. Course
INSERT INTO courses (
    id, teacher_id, category_id, title, description,
    skill_focus, difficulty_level, estimated_duration,
    is_featured, status, reviewed_at, reviewed_by,
    published_at, is_active, created_at
)
VALUES (
    '10000000-0000-0000-0060-000000000001',
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-0000000000c1',
    'IELTS Speaking Aim 6.0 - Lộ trình 5 Chặng',
    'Khóa học luyện nói IELTS Speaking mục tiêu Band 6.0 qua 5 chương bài giảng video từ phản xạ Part 1, triển khai Cue Card Part 2 đến thảo luận Part 3, kèm bài luyện chấm AI và bài thi Final Test tổng kết cuối khóa.',
    'SPEAKING',
    'INTERMEDIATE',
    1020,
    TRUE,
    'APPROVED',
    NOW(),
    '00000000-0000-0000-0000-000000000003',
    NOW(),
    TRUE,
    NOW() + INTERVAL '2 hours'
)
ON CONFLICT (id) DO NOTHING;

-- 2. Sections (5 sequential chapters, band_min/band_max = NULL)
INSERT INTO sections (id, course_id, title, description, ordering, band_min, band_max)
VALUES
    ('20000000-0000-0000-0060-000000000001', '10000000-0000-0000-0060-000000000001',
     'Chương 1: Nền tảng Phát âm & Phản xạ Speaking Part 1',
     'Làm chủ tiêu chí chấm điểm Band 6.0, ngữ điệu tự nhiên và cách trả lời trực diện câu hỏi Part 1.',
     1, NULL, NULL),
    ('20000000-0000-0000-0060-000000000002', '10000000-0000-0000-0060-000000000001',
     'Chương 2: Mở rộng câu trả lời Part 1 theo chủ đề quen thuộc',
     'Kỹ thuật trả lời 2–3 câu kèm lý do, ví dụ ngắn cho các nhóm chủ đề thường gặp.',
     2, NULL, NULL),
    ('20000000-0000-0000-0060-000000000003', '10000000-0000-0000-0060-000000000001',
     'Chương 3: Chiến thuật Cue Card Speaking Part 2 (Con người & Địa điểm)',
     'Cách lập dàn ý 1 phút hiệu quả và nói liên tục 2 phút cho nhóm chủ đề người và nơi chốn.',
     3, NULL, NULL),
    ('20000000-0000-0000-0060-000000000004', '10000000-0000-0000-0060-000000000001',
     'Chương 4: Kể chuyện & Trải nghiệm Speaking Part 2 (Sự kiện & Kỹ năng)',
     'Sử dụng linh hoạt thì quá khứ, từ nối mạch lạc khi mô tả trải nghiệm cá nhân và kỹ năng.',
     4, NULL, NULL),
    ('20000000-0000-0000-0060-000000000005', '10000000-0000-0000-0060-000000000001',
     'Chương 5: Lập luận Speaking Part 3 & Tổng kết cuối khóa',
     'Phát triển luận điểm, so sánh và nêu quan điểm xã hội ở Part 3 trước khi bước vào bài thi Final Test cuối khóa.',
     5, NULL, NULL)
ON CONFLICT (id) DO NOTHING;

-- 3. Lessons (17 video lessons using R2 sample videos IELTS_Speaking_Part_01.mp4 .. _17.mp4)
INSERT INTO lessons (
    id, section_id, title, lesson_type, video_url, video_duration,
    document_url, ordering, is_preview, status, reviewed_at
)
VALUES
    -- Chapter 1 (Videos 01-04)
    ('30000000-0000-0000-0060-000000000001', '20000000-0000-0000-0060-000000000001',
     'Bài 1: Tổng quan 4 tiêu chí chấm Speaking & Lộ trình đạt Band 6.0', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_01.mp4', 540,
     NULL, 1, TRUE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000002', '20000000-0000-0000-0060-000000000001',
     'Bài 2: Trọng âm câu, nối âm và nhịp điệu tự nhiên', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_02.mp4', 600,
     NULL, 2, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000003', '20000000-0000-0000-0060-000000000001',
     'Bài 3: Công thức Direct Answer + Reason cho Speaking Part 1', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_03.mp4', 570,
     NULL, 3, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000004', '20000000-0000-0000-0060-000000000001',
     'Bài 4: Thực hành chủ đề Work, Study & Daily Routine', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_04.mp4', 630,
     NULL, 4, FALSE, 'APPROVED', NOW()),

    -- Chapter 2 (Videos 05-08)
    ('30000000-0000-0000-0060-000000000005', '20000000-0000-0000-0060-000000000002',
     'Bài 5: Từ vựng ăn điểm chủ đề Hometown & Accommodation', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_05.mp4', 510,
     NULL, 1, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000006', '20000000-0000-0000-0060-000000000002',
     'Bài 6: Mở rộng ý chủ đề Technology & Social Media', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_06.mp4', 580,
     NULL, 2, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000007', '20000000-0000-0000-0060-000000000002',
     'Bài 7: Cách xử lý câu hỏi lạ và giữ độ trôi chảy (Fluency)', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_07.mp4', 480,
     NULL, 3, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000008', '20000000-0000-0000-0060-000000000002',
     'Bài 8: Thực hành chủ đề Health, Sports & Leisure Time', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_08.mp4', 600,
     NULL, 4, FALSE, 'APPROVED', NOW()),

    -- Chapter 3 (Videos 09-11)
    ('30000000-0000-0000-0060-000000000009', '20000000-0000-0000-0060-000000000003',
     'Bài 9: Chiến thuật ghi chú 1 phút (1-Minute Note-taking) trong Part 2', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_09.mp4', 660,
     NULL, 1, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000010', '20000000-0000-0000-0060-000000000003',
     'Bài 10: Mô tả Con người (Describe a Person Who Inspired You)', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_10.mp4', 720,
     NULL, 2, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000011', '20000000-0000-0000-0060-000000000003',
     'Bài 11: Mô tả Địa điểm (Describe a Quiet or Memorable Place)', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_11.mp4', 690,
     NULL, 3, FALSE, 'APPROVED', NOW()),

    -- Chapter 4 (Videos 12-14)
    ('30000000-0000-0000-0060-000000000012', '20000000-0000-0000-0060-000000000004',
     'Bài 12: Khung kể chuyện Past - Present - Reflection cho Part 2', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_12.mp4', 600,
     NULL, 1, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000013', '20000000-0000-0000-0060-000000000004',
     'Bài 13: Mô tả Kỹ năng & Học tập (Describe a Useful Skill)', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_13.mp4', 720,
     NULL, 2, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000014', '20000000-0000-0000-0060-000000000004',
     'Bài 14: Mô tả Sự kiện & Kỷ niệm đáng nhớ (Describe an Event)', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_14.mp4', 660,
     NULL, 3, FALSE, 'APPROVED', NOW()),

    -- Chapter 5 (Videos 15-17)
    ('30000000-0000-0000-0060-000000000015', '20000000-0000-0000-0060-000000000005',
     'Bài 15: Cấu trúc lập luận Point - Explain - Example trong Part 3', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_15.mp4', 750,
     NULL, 1, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000016', '20000000-0000-0000-0060-000000000005',
     'Bài 16: So sánh, đánh giá nguyên nhân - hệ quả các vấn đề xã hội', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_16.mp4', 780,
     NULL, 2, FALSE, 'APPROVED', NOW()),
    ('30000000-0000-0000-0060-000000000017', '20000000-0000-0000-0060-000000000005',
     'Bài 17: Tổng ôn chiến thuật phòng thi & Hướng dẫn bài Final Test 6.0', 'VIDEO',
     'https://pub-92f66525445045bca3f6d64be207aa2b.r2.dev/videos/IELTS_Speaking_Part_17.mp4', 540,
     NULL, 3, FALSE, 'APPROVED', NOW())
ON CONFLICT (id) DO NOTHING;

-- 4. Exercises (10 PRACTICE + 1 end-of-course FINAL_TEST on Chapter 5 / Lesson 17)
INSERT INTO exercises (
    id, lesson_id, title, instruction, audio_url, content,
    exercise_type, skill_type, time_limit, max_attempts, passing_score, ordering
)
VALUES
    -- Chapter 1 Practice
    ('40000000-0000-0000-0060-000000000001', '30000000-0000-0000-0060-000000000002',
     'Luyện nói Part 1 - Work & Academic Studies',
     'Trả lời trực diện câu hỏi trong 30–45 giây, kèm theo ít nhất một lý do rõ ràng.',
     NULL,
     '{"part": "QT_S_PART1", "topic": "TOPIC_EDUCATION", "prompt": "Do you work or are you a student? What do you enjoy most about your current job or studies?"}'::jsonb,
     'PRACTICE', 'SPEAKING', 120, 5, 5.50, 1),
    ('40000000-0000-0000-0060-000000000002', '30000000-0000-0000-0060-000000000004',
     'Luyện nói Part 1 - Daily Routine & Time Management',
     'Trả lời ngắn gọn, rõ ràng trong 30–45 giây và dùng các trạng từ chỉ tần suất tự nhiên.',
     NULL,
     '{"part": "QT_S_PART1", "topic": "TOPIC_WORK", "prompt": "What does your typical weekday morning look like, and do you prefer to get up early or sleep in?"}'::jsonb,
     'PRACTICE', 'SPEAKING', 120, 5, 5.50, 1),

    -- Chapter 2 Practice
    ('40000000-0000-0000-0060-000000000003', '30000000-0000-0000-0060-000000000006',
     'Luyện nói Part 1 - Smartphones & Digital Habits',
     'Mở rộng câu trả lời 2–3 câu bằng cách nêu ví dụ cụ thể về thói quen sử dụng điện thoại.',
     NULL,
     '{"part": "QT_S_PART1", "topic": "TOPIC_TECHNOLOGY", "prompt": "How often do you use your smartphone every day, and which apps are the most useful for you?"}'::jsonb,
     'PRACTICE', 'SPEAKING', 120, 5, 5.50, 1),
    ('40000000-0000-0000-0060-000000000004', '30000000-0000-0000-0060-000000000008',
     'Luyện nói Part 1 - Keeping Fit & Outdoor Activities',
     'Trình bày mạch lạc trong 30–45 giây và cố gắng sử dụng từ vựng về sức khỏe và thể thao.',
     NULL,
     '{"part": "QT_S_PART1", "topic": "TOPIC_HEALTH", "prompt": "What do you usually do to stay healthy, and do you prefer exercising indoors or outdoors?"}'::jsonb,
     'PRACTICE', 'SPEAKING', 120, 5, 5.50, 1),

    -- Chapter 3 Practice
    ('40000000-0000-0000-0060-000000000005', '30000000-0000-0000-0060-000000000010',
     'Luyện nói Part 2 - Describe a Teacher or Mentor Who Helped You',
     'Lập dàn ý nhanh trong 1 phút và nói liên tục 1–2 phút, bao quát đủ các ý gợi ý trong Cue Card.',
     NULL,
     '{"part": "QT_S_PART2", "topic": "TOPIC_EDUCATION", "prompt": "Describe a teacher or mentor who helped you a lot.\nYou should say:\n- who this person was\n- how you knew him or her\n- what he or she helped you with\nand explain why this person was important to you."}'::jsonb,
     'PRACTICE', 'SPEAKING', 180, 5, 6.00, 1),
    ('40000000-0000-0000-0060-000000000006', '30000000-0000-0000-0060-000000000011',
     'Luyện nói Part 2 - Describe a Quiet Place You Enjoy Visiting',
     'Tập trung miêu tả không gian, cảm xúc cá nhân và lý do bạn chọn nơi đó để thư giãn.',
     NULL,
     '{"part": "QT_S_PART2", "topic": "TOPIC_ENVIRONMENT", "prompt": "Describe a quiet place you like to go to relax.\nYou should say:\n- where it is\n- how often you go there\n- what you usually do there\nand explain why you find this place peaceful."}'::jsonb,
     'PRACTICE', 'SPEAKING', 180, 5, 6.00, 1),

    -- Chapter 4 Practice
    ('40000000-0000-0000-0060-000000000007', '30000000-0000-0000-0060-000000000013',
     'Luyện nói Part 2 - Describe a Practical Skill You Learned Online',
     'Áp dụng cấu trúc Past - Present - Reflection để kể lại quá trình học một kỹ năng trực tuyến.',
     NULL,
     '{"part": "QT_S_PART2", "topic": "TOPIC_TECHNOLOGY", "prompt": "Describe a practical skill you learned from the internet.\nYou should say:\n- what the skill is\n- when and why you decided to learn it\n- how you learned it online\nand explain how useful this skill is for you today."}'::jsonb,
     'PRACTICE', 'SPEAKING', 180, 5, 6.00, 1),
    ('40000000-0000-0000-0060-000000000008', '30000000-0000-0000-0060-000000000014',
     'Luyện nói Part 2 - Describe a Memorable Community or Cultural Event',
     'Sử dụng thì quá khứ đơn và quá khứ tiếp diễn linh hoạt để tường thuật lại sự kiện.',
     NULL,
     '{"part": "QT_S_PART2", "topic": "TOPIC_SOCIETY", "prompt": "Describe a memorable local festival or community event you attended.\nYou should say:\n- what the event was and where it took place\n- who you went with\n- what happened during the event\nand explain why it left a strong impression on you."}'::jsonb,
     'PRACTICE', 'SPEAKING', 180, 5, 6.00, 1),

    -- Chapter 5 Practice
    ('40000000-0000-0000-0060-000000000009', '30000000-0000-0000-0060-000000000015',
     'Luyện nói Part 3 - Online Education vs Traditional Classrooms',
     'Trình bày theo cấu trúc Point - Explain - Example trong 60–90 giây.',
     NULL,
     '{"part": "QT_S_PART3", "topic": "TOPIC_EDUCATION", "prompt": "Do you think online classes will eventually replace traditional classrooms? What are the main advantages and drawbacks of each?"}'::jsonb,
     'PRACTICE', 'SPEAKING', 180, 5, 6.00, 1),
    ('40000000-0000-0000-0060-000000000010', '30000000-0000-0000-0060-000000000016',
     'Luyện nói Part 3 - Work-Life Balance in Modern Cities',
     'Phân tích nguyên nhân, so sánh thế hệ hoặc bối cảnh thành thị và đề xuất giải pháp thực tế.',
     NULL,
     '{"part": "QT_S_PART3", "topic": "TOPIC_WORK", "prompt": "Why do many people in big cities find it difficult to maintain a good work-life balance, and what can employers do to help?"}'::jsonb,
     'PRACTICE', 'SPEAKING', 180, 5, 6.00, 1),

    -- End-of-course Final Test (hosted ONLY in Chapter 5 / Lesson 17)
    ('40000000-0000-0000-0060-000000000099', '30000000-0000-0000-0060-000000000017',
     'Speaking Final Test - Tổng kết cuối khóa Aim 6.0',
     'Bài kiểm tra tổng kết cuối khóa IELTS Speaking Aim 6.0 (thời gian làm bài: 3 phút). Hãy đọc kỹ đề Cue Card bên dưới, triển khai đầy đủ các gợi ý kèm lý do và ví dụ thực tế trong khoảng 1–2 phút nói liên tục.',
     NULL,
     '{"part": "QT_S_PART2", "topic": "TOPIC_EDUCATION", "prompt": "Describe an important goal you set for yourself and worked hard to achieve.\nYou should say:\n- what the goal was and when you set it\n- what steps you took to achieve it\n- what difficulties you overcame along the way\nand explain how achieving or working towards this goal has benefited you."}'::jsonb,
     'FINAL_TEST', 'SPEAKING', 180, 2, 6.00, 10)
ON CONFLICT (id) DO NOTHING;

-- 5. Question Groups (1 per exercise)
INSERT INTO question_groups (
    id, exercise_id, group_title, question_type, question_range, correct_answer_count, ordering
)
VALUES
    ('60000000-0000-0000-0060-000000000001', '40000000-0000-0000-0060-000000000001', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000002', '40000000-0000-0000-0060-000000000002', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000003', '40000000-0000-0000-0060-000000000003', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000004', '40000000-0000-0000-0060-000000000004', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000005', '40000000-0000-0000-0060-000000000005', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000006', '40000000-0000-0000-0060-000000000006', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000007', '40000000-0000-0000-0060-000000000007', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000008', '40000000-0000-0000-0060-000000000008', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000009', '40000000-0000-0000-0060-000000000009', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000010', '40000000-0000-0000-0060-000000000010', 'Speaking Prompt', 'SPEAKING', '1', 1, 1),
    ('60000000-0000-0000-0060-000000000099', '40000000-0000-0000-0060-000000000099', 'Speaking Prompt', 'SPEAKING', '1', 1, 1)
ON CONFLICT (id) DO NOTHING;

-- 6. Questions (1 per exercise so progress & question counts match)
INSERT INTO questions (
    id, exercise_id, question_group_id, question_text, question_type, points, ordering
)
VALUES
    ('50000000-0000-0000-0060-000000000001', '40000000-0000-0000-0060-000000000001', '60000000-0000-0000-0060-000000000001',
     'Do you work or are you a student? What do you enjoy most about your current job or studies?',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000002', '40000000-0000-0000-0060-000000000002', '60000000-0000-0000-0060-000000000002',
     'What does your typical weekday morning look like, and do you prefer to get up early or sleep in?',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000003', '40000000-0000-0000-0060-000000000003', '60000000-0000-0000-0060-000000000003',
     'How often do you use your smartphone every day, and which apps are the most useful for you?',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000004', '40000000-0000-0000-0060-000000000004', '60000000-0000-0000-0060-000000000004',
     'What do you usually do to stay healthy, and do you prefer exercising indoors or outdoors?',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000005', '40000000-0000-0000-0060-000000000005', '60000000-0000-0000-0060-000000000005',
     'Describe a teacher or mentor who helped you a lot. You should say: who this person was, how you knew him or her, what he or she helped you with, and explain why this person was important to you.',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000006', '40000000-0000-0000-0060-000000000006', '60000000-0000-0000-0060-000000000006',
     'Describe a quiet place you like to go to relax. You should say: where it is, how often you go there, what you usually do there, and explain why you find this place peaceful.',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000007', '40000000-0000-0000-0060-000000000007', '60000000-0000-0000-0060-000000000007',
     'Describe a practical skill you learned from the internet. You should say: what the skill is, when and why you decided to learn it, how you learned it online, and explain how useful this skill is for you today.',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000008', '40000000-0000-0000-0060-000000000008', '60000000-0000-0000-0060-000000000008',
     'Describe a memorable local festival or community event you attended. You should say: what the event was and where it took place, who you went with, what happened during the event, and explain why it left a strong impression on you.',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000009', '40000000-0000-0000-0060-000000000009', '60000000-0000-0000-0060-000000000009',
     'Do you think online classes will eventually replace traditional classrooms? What are the main advantages and drawbacks of each?',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000010', '40000000-0000-0000-0060-000000000010', '60000000-0000-0000-0060-000000000010',
     'Why do many people in big cities find it difficult to maintain a good work-life balance, and what can employers do to help?',
     'SPEAKING', 9.00, 1),
    ('50000000-0000-0000-0060-000000000099', '40000000-0000-0000-0060-000000000099', '60000000-0000-0000-0060-000000000099',
     'Describe an important goal you set for yourself and worked hard to achieve. You should say: what the goal was and when you set it, what steps you took to achieve it, what difficulties you overcame along the way, and explain how achieving or working towards this goal has benefited you.',
     'SPEAKING', 9.00, 1)
ON CONFLICT (id) DO NOTHING;

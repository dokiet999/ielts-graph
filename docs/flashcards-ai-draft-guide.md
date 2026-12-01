# Hướng dẫn tham khảo nhánh mẫu Flashcards & AI Trích xuất từ vựng (`draft/flashcards-ai-draft`)

> Nhánh `draft/flashcards-ai-extract` (tách từ `feature/lms-progress-grading-and-final-test` tại commit `a68198b`) chứa code mẫu hoàn chỉnh cho chức năng **Vocabulary / Flashcards ôn tập**, **đồng bộ tiến độ khóa học** và **AI trích xuất từ vựng dạng bản nháp dành cho Giáo viên** để cả team đọc tham khảo, review và chỉnh sửa trước khi merge chính thức.

---

## 1. Tóm tắt kiến trúc & quy tắc thiết kế

- **Quyền sử dụng AI**: Chỉ **Giáo viên** (`TeacherFlashcardController`) được gọi AI trích xuất từ vựng. AI chỉ sinh **bản nháp (draft)** chưa lưu DB để giáo viên chỉnh sửa, chọn/bỏ thẻ và bấm lưu.
- **Tiến độ khóa học gộp đồng đều**: Tổng đầu mục hoàn thành khóa học tính theo công thức `totalExercises + totalDecks` (bài tập + bộ flashcards trong các bài học thuộc khóa học).
- **Điều kiện hoàn thành bộ Flashcard**: Học viên ghi nhớ **≥ 80% số thẻ** trong bộ (`learnedCards / totalCards >= 0.8`), tính không lùi trạng thái hoàn thành deck nếu ôn lại và đánh dấu quên.
- **Tách biệt bộ từ Khóa học (`COURSE`) và Cá nhân (`PERSONAL`)**: Bộ `PERSONAL` phục vụ tự ôn và lưu nhanh từ khi đọc bài Reading, không tính vào % hoàn thành khóa học.

---

## 2. Database Schema

- Migration: `backend/ielts-backend/ielts-backend/src/main/resources/db/migration/V23__add_flashcards.sql`
  - `flashcard_decks`: Lưu thông tin bộ thẻ (`deck_type` = `COURSE` gắn `lesson_id`, hoặc `PERSONAL` gắn `owner_user_id`), `topic_tag`, `ai_generated`.
  - `flashcards`: Lưu từng từ vựng (`term`, `phonetic`, `part_of_speech`, `definition_vi`, `definition_en`, `example_sentence`, `collocations`, `synonyms`, `band_level`, `audio_url`).
  - `user_flashcard_progress`: Trạng thái SM-2 của từng thẻ (`status`, `ease_factor`, `interval_days`, `repetitions`, `lapses`, `next_review_at`).
  - `user_deck_progress`: Theo dõi tiến độ từng deck (`learned_cards`, `mastered_cards`, `completed_at`).
  - `user_flashcard_review_logs`: Lịch sử lượt ôn tập của học viên.
  - Kèm dữ liệu mẫu (seed) cho các bộ thẻ Reading & Listening demo.

---

## 3. Backend (Spring Boot)

### A. Học viên & Lịch ôn tập
- `controller/FlashcardController.java`:
  - `GET /api/flashcards/hub`: Trang tổng hợp Vocabulary (thẻ cần ôn, bộ từ khóa học, bộ từ cá nhân).
  - `GET /api/flashcards/due` & `GET /api/flashcards/decks/{deckId}/study?mode=DUE|ALL|UNLEARNED`: Tải phiên học.
  - `POST /api/flashcards/cards/{cardId}/review`: Ghi nhận lượt ôn, cập nhật SM-2 và đồng bộ tiến độ khóa học.
  - CRUD bộ thẻ cá nhân (`/api/flashcards/personal/decks/**`, `/api/flashcards/personal/cards/**`) và lưu nhanh (`/api/flashcards/personal/quick-save`).
- `service/implement/FlashcardServiceImpl.java`: Nghiệp vụ học viên & bộ thẻ cá nhân.
- `service/flashcard/Sm2Scheduler.java`: Thuật toán lặp lại ngắt quãng SM-2.

### B. Đồng bộ tiến độ khóa học
- `service/progress/EnrollmentProgressSyncService.java`
- `service/progress/LearningProgressReader.java`
- `service/implement/TeacherProgressServiceImpl.java`
- `service/implement/CourseServiceImpl.java`
- Các response tiến độ (`CourseDetailResponse`, `MyCourseResponse`, `SectionWithLessonsResponse`, `LessonSummaryResponse`, `CourseProgressOverviewResponse`, `StudentCourseProgressDetailResponse`, `CourseStudentProgressItemResponse`) và `SectionController`, `LessonController`, `SecurityConfig`.

### C. Giáo viên & AI Trích xuất từ vựng (Draft-only)
- `controller/TeacherFlashcardController.java`:
  - CRUD bộ thẻ & từng thẻ thuộc bài học giáo viên sở hữu (`/api/teacher/lessons/{lessonId}/flashcards`, `/api/teacher/flashcard-decks/**`, `/api/teacher/flashcards/**`).
  - `POST /api/teacher/lessons/{lessonId}/flashcard-decks/ai-extract`: Gọi AI tạo bản nháp (chỉ đọc, không ghi DB).
- `service/implement/TeacherFlashcardServiceImpl.java`:
  - Kiểm tra quyền sở hữu bài học và khóa sửa khi bài học/khóa học đang `PENDING_REVIEW`.
  - Gom ngữ cảnh từ bài tập trong bài (`Exercise`, `Question.readingPassage`, `transcript`, `prompt`) kết hợp chủ đề/văn bản giáo viên nhập (`LESSON_CONTENT`, `CUSTOM_TOPIC`, `HYBRID`) và loại trừ các từ đã tồn tại (`excludeTerms`).
- `service/flashcard/FlashcardAiExtractor.java`:
  - Nạp system prompt `src/main/resources/ai/prompts/flashcard_extract_v1.system.txt` và JSON Schema `src/main/resources/ai/schemas/flashcard_extract_v1.schema.json`.
  - Dùng `PromptSanitizer` bọc thẻ `<topic>`, `<exclude_terms>`, `<source_text>` chống prompt injection, gọi `LlmClient` (`GeminiLlmClient`), có retry tối đa 1 lần, validate JSON Schema và khử trùng lặp `term`.

---

## 4. Frontend (React + TypeScript)

### A. Giao diện Học viên (`/vocabulary`)
- `frontend/src/features/flashcards/FlashcardsHubPage.tsx`: Trang `/vocabulary` (`/flashcards` redirect về `/vocabulary`), lọc theo chip chủ đề, tìm kiếm, quản lý tab Bộ từ khóa học & Bộ từ cá nhân.
- `frontend/src/features/flashcards/SectionFlashcardsPage.tsx`: Tab Vocabulary trong từng giai đoạn khóa học (`/learn/:courseId/:sectionId/vocabulary`).
- `frontend/src/features/flashcards/FlashcardDeckCard.tsx`: Thẻ bộ từ đồng bộ giao diện với `ExerciseCard` (Bài luyện / Mock test).
- `frontend/src/features/flashcards/VocabularyDeckDetailPage.tsx`: Chi tiết bộ từ (`/vocabulary/:deckId`) gồm bộ lọc trạng thái, ẩn định nghĩa, danh sách từ mở rộng ngữ cảnh, modal **Xem thẻ lớn** 2 cột có phím tắt `←`/`→`/`Esc`, và tab Flashcard lật 3D.
- `frontend/src/features/flashcards/FlipFlashcard.tsx` + `frontend/src/styles/globals.css`: Hiệu ứng lật thẻ 3D CSS (`perspective`, `rotateY(180deg)`).
- `frontend/src/features/flashcards/FlashcardStudyPage.tsx`: Phiên học tập (`/flashcards/study/:deckId` & `/flashcards/review-due`) với 2 hành động gọn **Ôn lại sau** và **Tiếp theo**.
- Tích hợp lưu nhanh từ popup tra từ Reading (`LookupPopup.tsx`) và hiển thị tiến độ gộp trong `OverviewPage.tsx`, `SyllabusPage.tsx`, `LessonPage.tsx`, `CourseCard.tsx`, `CourseDetailPage.tsx`, `HomePage.tsx`.

### B. Giao diện Giáo viên & Admin
- `frontend/src/features/teacher/TeacherLessonFlashcardsPage.tsx`: Quản lý bộ thẻ & thẻ trong từng bài học (`/teacher/lessons/:lessonId/flashcards`).
- `frontend/src/features/teacher/AiExtractFlashcardsDialog.tsx`: Modal cho phép chọn nguồn (`HYBRID` / `LESSON_CONTENT` / `CUSTOM_TOPIC`), tạo bản nháp bằng AI, sửa/tick chọn từng thẻ trước khi lưu thành bộ mới hoặc ghép vào bộ có sẵn.
- Cập nhật hiển thị tiến độ flashcard ở `TeacherCourseDetailPage.tsx`, `TeacherCourseStudentsPage.tsx`, `TeacherStudentDetailPage.tsx`, `AdminStudentDetailPage.tsx`.

---

## 5. Lệnh kiểm thử tham khảo

### Backend
```powershell
Set-Location backend/ielts-backend/ielts-backend
.\mvnw.cmd test "-Dtest=Sm2SchedulerTest,FlashcardAiExtractorTest"
```
> Lưu ý: Các test `@SpringBootTest` (như `FlashcardControllerTest`) cần biến môi trường PostgreSQL (`DB_USERNAME`, `DB_PASSWORD`, cổng 5433) để khởi tạo Spring context.

### Frontend
```powershell
Set-Location frontend
npm run typecheck
npm test
npm run build
```

---

## 6. Gợi ý các điểm team có thể xem và chỉnh sửa tiếp

1. **Ảnh minh họa từng từ vựng (`image_url`)**: Hiện bảng `flashcards` chưa có cột `image_url`; có thể thêm migration mở rộng nếu muốn hiển thị ảnh ở danh sách từ và mặt trước modal Xem thẻ lớn.
2. **Sửa/xóa từng thẻ lẻ trong bộ cá nhân trên UI**: Backend `FlashcardController` đã có `PUT/DELETE /api/flashcards/personal/cards/{cardId}`, team có thể gắn thêm nút sửa/xóa trực tiếp trong `VocabularyDeckDetailPage` khi mở bộ `PERSONAL`.
3. **Tinh chỉnh Prompt & Schema AI**: Chỉnh trực tiếp ở `flashcard_extract_v1.system.txt` và `flashcard_extract_v1.schema.json` nếu muốn đổi format ví dụ, số collocations hoặc ngôn ngữ giải thích.

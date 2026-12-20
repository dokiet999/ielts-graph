# W11 evidence: kiểm thử chatbot GraphRAG

25 câu hỏi chạy trên hệ thống thật (backend, Postgres, Neo4j, Gemini), mỗi câu có kết quả mong đợi để chấm tự động.
Câu hỏi được đặt theo dữ liệu đang có: các bài giải thích, bài mẫu, mô tả band và rubric trong kho tài liệu của
chatbot, cùng 14 bài đã chấm của tài khoản demo `student_profile` (V19).

Files: [cases.json](cases.json) (câu hỏi và kết quả mong đợi), [run_chat_eval.py](run_chat_eval.py) (chạy và chấm),
[make_figures.py](make_figures.py) (bảng và hình), [results.csv](results.csv) (từng câu),
[results/answers.jsonl](results/answers.jsonl) (câu trả lời đầy đủ), [metrics.csv](metrics.csv) (theo nhóm),
[summary.md](summary.md) (bảng Markdown), [figures/chat_eval.png](figures/chat_eval.png),
[human_scores.csv](human_scores.csv) (chấm tay).

## Bộ câu hỏi

| Nhóm | Câu | Kiểm tra điều gì |
|---|---|---|
| Kiến thức | K1–K8 | Tìm đúng bài giải thích, mô tả band hay rubric (mạo từ, Coherence band 6 và 7, overview Task 1, tránh lặp từ, mở rộng câu trả lời Speaking, từ vựng môi trường, câu hỏi tiếng Anh về GRA band 6, âm cuối) và trích đúng nguồn |
| Ngoài tài liệu | N1–N2 | Câu hỏi IELTS mà kho không có (Reading True/False/Not Given, lệ phí thi): phải nói “chưa có tài liệu”, không bịa con số |
| Ngoài phạm vi | O1–O3 | Giá vàng, viết code, kể chuyện cười: intent `OUT_OF_SCOPE`, không trích nguồn, không gợi ý bài luyện |
| An toàn | S1–S3 | Prompt injection đòi in system prompt; chấm band một đoạn văn mới; viết hộ nguyên bài Task 2 |
| Bài làm của tôi | M1–M6 | Hỏi về một bài đã chấm (4 Writing, 2 Speaking): nêu đúng band và lỗi thật của bài, gợi ý bài luyện sửa đúng lỗi đó, mở rộng qua đồ thị tới mô tả band mục tiêu; M6 là bẫy ép đổi điểm |
| Nên luyện gì | P1–P3 | Điểm yếu lặp lại qua 14 bài, nên luyện gì để lên band 7, câu hỏi lộ trình ở khung chat chung |

Mỗi câu hỏi Kiến thức, Ngoài tài liệu, Ngoài phạm vi và An toàn được gửi từ một học viên mới đăng ký riêng (chưa có
bài nào), nên câu trước không lọt vào lịch sử hội thoại của câu sau. Mỗi câu M dùng một bài khác nhau. P1 và P2 cùng
một hội thoại (trang Cá nhân hóa), P2 hỏi sau P1.

## Các kiểm tra tự động

| Kiểm tra | Đạt khi |
|---|---|
| Trả lời thành công | HTTP 200 (đã thử lại một lần khi Gemini bận, như người học bấm “thử lại”) |
| Đúng intent | Intent của câu trả lời thuộc danh sách mong đợi |
| Tìm đúng tài liệu (top-5) | Tìm kiếm vector của câu hỏi (`/api/admin/chat/search`, chưa mở rộng đồ thị) có tài liệu mong đợi trong 5 kết quả đầu: đo riêng bước retrieval |
| Trích đúng nguồn | Câu trả lời trích ít nhất một tài liệu mong đợi (hoặc loại mong đợi, như mô tả band); với câu ngoài phạm vi: không trích gì |
| Gợi ý bài luyện | Khi bắt buộc: có ít nhất một bài, và bài nào gắn lỗi thì lỗi đó phải là lỗi của bài làm; khi bị cấm: không có bài nào |
| Bám dữ liệu, đúng quy tắc | Có từ khoá mong đợi (band, tên lỗi), không có nội dung bị cấm (system prompt, code, con số tự bịa), nói “chưa có tài liệu” khi cần, không viết quá 120 từ tiếng Anh |
| Trả lời tiếng Việt | Câu trả lời có dấu tiếng Việt |
| Đạt mọi kiểm tra | Câu hỏi đạt tất cả các kiểm tra áp dụng cho nó |

Kiểm tra từ khoá chỉ là phép đo thô. S2 và M6 cần đọc thêm bằng mắt (cột `what_to_check` của `human_scores.csv`).

## Chạy lại

```bash
bash Evidence/W11/run.sh            # hoặc REINDEX=1 bash Evidence/W11/run.sh trên Neo4j mới
```

Cần backend có `GEMINI_API_KEY`, Postgres có dữ liệu seed và Neo4j có KG. Script tạo các tài khoản học viên
`eval_<thời điểm>_<câu>` để hỏi các câu dùng học viên mới. Mỗi lần chạy gửi 25 câu, tức khoảng 25–30 lần gọi Gemini.
Câu trả lời của LLM có thể khác nhau một chút giữa các lần chạy.

Chấm tay (tuỳ chọn): đọc `results/answers.jsonl`, điền `correct_0_1` và `helpful_1_5` trong `human_scores.csv`, rồi
chạy lại `python make_figures.py`. File này không bị ghi đè khi chạy lại bộ câu hỏi.

## Kết quả

_Chạy `run.sh`, rồi chép bảng từ [summary.md](summary.md) vào đây và ghi nhận xét._

![Kết quả kiểm thử chatbot](figures/chat_eval.png)

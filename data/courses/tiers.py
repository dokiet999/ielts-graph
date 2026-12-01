"""Band tiers of the courses and the rules a prompt must follow to sit in a tier."""

from dataclasses import dataclass


@dataclass(frozen=True)
class Tier:
    key: str
    band_min: float
    band_max: float
    title: str


TIERS = [
    Tier("B0", 1.0, 3.5, "Band dưới 4.0"),
    Tier("B1", 4.0, 5.0, "Band 4.0–5.0"),
    Tier("B2", 5.5, 6.0, "Band 5.5–6.0"),
    Tier("B3", 6.5, 7.0, "Band 6.5–7.0"),
    Tier("B4", 7.5, 9.0, "Band 7.5+"),
]
TIER = {t.key: t for t in TIERS}

# KG v1 topics (kg/build/ontology_v1.py TOPICS): social ones for Writing Task 2 and Speaking Part 3,
# personal ones for Speaking Parts 1 and 2.
SOCIAL_TOPICS = ["TOPIC_EDUCATION", "TOPIC_TECHNOLOGY", "TOPIC_ENVIRONMENT", "TOPIC_HEALTH", "TOPIC_WORK",
                 "TOPIC_SOCIETY", "TOPIC_GLOBALISATION", "TOPIC_CRIME"]
PERSONAL_TOPICS = ["TOPIC_HOMETOWN", "TOPIC_HOBBIES", "TOPIC_TRAVEL", "TOPIC_PEOPLE"]

# What a tier asks for, per skill (shown as the section description)
DESCRIPTIONS = {
    "WRITING": {
        "B0": "Đề ngắn, chủ đề quen thuộc, biểu đồ đơn giản: luyện viết câu đúng và nêu ý rõ ràng.",
        "B1": "Chủ đề đời sống thường ngày, một vế câu hỏi: luyện trả lời đủ ý và chia đoạn.",
        "B2": "Đề hai vế, biểu đồ có so sánh: luyện phát triển ý có lý do, ví dụ và câu tổng quan.",
        "B3": "Đề về chính sách, process và map: luyện lập luận nhiều chiều và chọn đặc điểm chính.",
        "B4": "Đề trừu tượng, nhiều sắc thái, số liệu sát nhau: luyện lập luận chặt và từ vựng chính xác.",
    },
    "SPEAKING": {
        "B0": "Câu hỏi ngắn về bản thân: luyện trả lời thành câu đầy đủ.",
        "B1": "Chủ đề quen thuộc: luyện nói thêm lý do và ví dụ.",
        "B2": "Part 3 có so sánh và nguyên nhân: luyện mở rộng câu trả lời.",
        "B3": "Part 3 về xã hội và dự đoán: luyện lập luận và nói liền mạch.",
        "B4": "Câu hỏi đánh giá và giả định: luyện diễn đạt quan điểm có sắc thái.",
    },
    "READING": {
        "B0": "Bài đọc ngắn, câu đơn giản: luyện tìm thông tin cụ thể.",
        "B1": "Bài đọc khoảng 300 từ: luyện True/False và điền từ.",
        "B2": "Bài đọc dài, nhiều dạng câu hỏi: luyện skimming và scanning.",
        "B3": "Bài đọc học thuật, từ vựng khó hơn: luyện Not Given và đọc hiểu chi tiết.",
        "B4": "Bài đọc dài, lập luận phức tạp: luyện matching headings và suy luận.",
    },
    "LISTENING": {
        "B0": "Hội thoại đời thường (Section 1): luyện nghe tên, số và ngày tháng.",
        "B1": "Hội thoại và thông báo (Section 1–2): luyện nghe chi tiết.",
        "B2": "Độc thoại về địa điểm, dịch vụ (Section 2): luyện nghe theo trình tự.",
        "B3": "Thảo luận học thuật (Section 3): luyện nghe ý kiến của nhiều người.",
        "B4": "Bài giảng (Section 4): luyện nghe thông tin học thuật dày đặc.",
    },
}

# Writing Task 2: essay types allowed in each tier, and the longest question (words)
TASK2_TYPES = {
    "B0": {"QT_W2_OPINION"},
    "B1": {"QT_W2_OPINION", "QT_W2_ADV_DISADV"},
    "B2": {"QT_W2_DISCUSSION", "QT_W2_PROBLEM_SOLUTION", "QT_W2_ADV_DISADV"},
    "B3": {"QT_W2_TWO_PART", "QT_W2_DISCUSSION", "QT_W2_PROBLEM_SOLUTION", "QT_W2_OPINION"},
    "B4": {"QT_W2_OPINION", "QT_W2_DISCUSSION", "QT_W2_TWO_PART"},
}
TASK2_MAX_WORDS = {"B0": 20, "B1": 30, "B2": 45, "B3": 55, "B4": 60}
TASK2_MIN_WORDS = {"B0": 8, "B1": 12, "B2": 20, "B3": 22, "B4": 25}

# Writing Task 1: chart kinds allowed in each tier and the number of data values
TASK1_KINDS = {
    "B0": {"bar", "table"},
    "B1": {"line", "pie"},
    "B2": {"line", "bar", "table"},
    "B3": {"process", "map", "mixed"},
    "B4": {"mixed", "line"},
}
TASK1_VALUES = {"B0": (3, 4), "B1": (5, 8), "B2": (9, 16), "B3": (0, 16), "B4": (16, 40)}

# Speaking: parts allowed in each tier; Part 3 questions get longer and more abstract
SPEAKING_PARTS = {
    "B0": {"QT_S_PART1", "QT_S_PART2", "QT_S_PART3"},
    "B1": {"QT_S_PART1", "QT_S_PART2", "QT_S_PART3"},
    "B2": {"QT_S_PART1", "QT_S_PART2", "QT_S_PART3"},
    "B3": {"QT_S_PART1", "QT_S_PART2", "QT_S_PART3"},
    "B4": {"QT_S_PART2", "QT_S_PART3"},
}
PART3_MAX_WORDS = {"B0": 12, "B1": 14, "B2": 22, "B3": 24, "B4": 30}

# Reading: passage length and question types of each tier
READING_WORDS = {"B0": (120, 250), "B1": (250, 360), "B2": (350, 560), "B3": (350, 560), "B4": (580, 900)}
READING_TYPES = {
    "B0": {"MULTIPLE_CHOICE", "FILL_BLANK"},
    "B1": {"MULTIPLE_CHOICE", "FILL_BLANK", "TRUE_FALSE"},
    "B2": {"MULTIPLE_CHOICE", "FILL_BLANK", "TRUE_FALSE", "MATCHING"},
    "B3": {"MULTIPLE_CHOICE", "FILL_BLANK", "TRUE_FALSE", "MATCHING"},
    "B4": {"MULTIPLE_CHOICE", "FILL_BLANK", "TRUE_FALSE", "MATCHING"},
}

# Minimum number of new prompts per tier
MIN_PER_TIER = {"WRITING_T2": 6, "WRITING_T1": 3, "SPEAKING": 4}

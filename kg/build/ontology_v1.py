"""KG v1 ontology additions (everything except the practice Resources, which are in content/).

Read by build_v1.py. v0 IDs are frozen: this file only adds nodes and relations, and adds new properties
(remediable, category, ai_detected) to the v0 ErrorTypes.
"""

WRITING_DESCRIPTORS = "IELTS Writing Band Descriptors (updated May 2023; ielts.org)"
SPEAKING_DESCRIPTORS = "IELTS Speaking Band Descriptors (ielts.org)"
AUTHOR = "KG v1 draft (to be reviewed by the supervisor)"

# ---------------------------------------------------------------------------------------------------------------
# New SubSkills: (id, name_vi, name_en, [criteria])
SUBSKILLS = [
    ("SUB_LESS_COMMON_VOCAB", "Dùng từ ít phổ biến", "Less common vocabulary", ["CRIT_W_LR", "CRIT_S_LR"]),
    ("SUB_REGISTER", "Văn phong phù hợp", "Appropriate register and style", ["CRIT_W_LR", "CRIT_S_LR"]),
    ("SUB_GRAMMAR_RANGE", "Đa dạng cấu trúc ngữ pháp", "Range of grammatical structures", ["CRIT_W_GRA", "CRIT_S_GRA"]),
    ("SUB_PROGRESSION", "Phát triển ý mạch lạc qua cả bài", "Clear progression of ideas", ["CRIT_W_CC"]),
    ("SUB_CONNECTED_SPEECH", "Nối âm và nuốt âm", "Connected speech", ["CRIT_S_P"]),
]

# New prerequisite links: (prerequisite, subskill)
PREREQUISITES = [
    ("SUB_WORD_CHOICE", "SUB_LESS_COMMON_VOCAB"),
    ("SUB_COMPLEX_SENTENCE", "SUB_GRAMMAR_RANGE"),
    ("SUB_PARAGRAPHING", "SUB_PROGRESSION"),
    ("SUB_WORD_STRESS", "SUB_CONNECTED_SPEECH"),
]

# New ErrorTypes: (id, name_vi, name_en, errant_code, affects, source of the AFFECTS link)
# Emitted by the AI grader since writing-v1.4 / speaking-v1.3 (ai_detected = true). ERR_FINAL_SOUND comes from the
# pronunciation call, which hears the audio, and is shown as a practice hint only.
ERRORS = [
    ("ERR_FINAL_SOUND", "Bỏ hoặc đọc sai âm cuối", "Dropped or wrong final sound", "", "SUB_SOUND",
     "Final consonant deletion of Vietnamese learners (DOAJ 82714c90; TeachingEnglish MDA 2017)"),
    ("ERR_VERB_FORM", "Sai dạng động từ", "Wrong verb form", "VERB:FORM", "SUB_VERB_TENSE", "ERRANT VERB:FORM"),
    ("ERR_WORD_ORDER", "Sai trật tự từ", "Wrong word order", "WO", "SUB_COMPLEX_SENTENCE", "ERRANT WO"),
    ("ERR_INFORMAL_STYLE", "Văn phong quá thân mật", "Too informal for the task", "", "SUB_REGISTER",
     WRITING_DESCRIPTORS + " (LR: style)"),
    ("ERR_OVERGENERALISE", "Khái quát quá mức thiếu dẫn chứng", "Over-generalisation without support", "",
     "SUB_IDEA_DEV", WRITING_DESCRIPTORS + " (TR band 7: may over-generalise)"),
]

# remediable: a short drill or lesson can fix it. false: a slip or a habit that improves with practice
# strategies and more speaking/writing, so the recommendation shows a strategy, not another drill.
ERROR_ATTRS = {
    "ERR_NO_OVERVIEW": ("task", True), "ERR_MISSING_KEY_FEATURE": ("task", True),
    "ERR_DATA_INACCURATE": ("task", True), "ERR_OFF_TOPIC": ("task", False), "ERR_PARTIAL_ANSWER": ("task", True),
    "ERR_UNDER_LENGTH": ("task", False), "ERR_UNCLEAR_POSITION": ("task", True), "ERR_UNDERDEVELOPED": ("task", True),
    "ERR_OVERGENERALISE": ("task", True),
    "ERR_LINKER_MISUSE": ("coherence", True), "ERR_LINKER_OVERUSE": ("coherence", True),
    "ERR_NO_PARAGRAPH": ("coherence", True), "ERR_UNCLEAR_REFERENCE": ("coherence", True),
    "ERR_WORD_CHOICE": ("lexis", True), "ERR_COLLOCATION": ("lexis", True), "ERR_REPETITION": ("lexis", True),
    "ERR_SPELLING": ("lexis", False), "ERR_WORD_FORM": ("lexis", True), "ERR_INFORMAL_STYLE": ("lexis", True),
    "ERR_ARTICLE": ("grammar", True), "ERR_VERB_TENSE": ("grammar", True), "ERR_SVA": ("grammar", True),
    "ERR_NOUN_NUM": ("grammar", True), "ERR_PREP": ("grammar", True), "ERR_SENT_STRUCTURE": ("grammar", True),
    "ERR_PUNCT": ("grammar", True), "ERR_VERB_FORM": ("grammar", True), "ERR_WORD_ORDER": ("grammar", True),
    "ERR_LONG_PAUSE": ("fluency", False), "ERR_SELF_CORRECTION": ("fluency", False),
    "ERR_SHORT_ANSWER": ("fluency", True),
    "ERR_MISPRONOUNCE": ("pronunciation", True), "ERR_WORD_STRESS": ("pronunciation", True),
    "ERR_MONOTONE": ("pronunciation", True), "ERR_FINAL_SOUND": ("pronunciation", True),
}

# ---------------------------------------------------------------------------------------------------------------
# Topics: (id, name_vi, name_en, group). social = Writing Task 2 and Speaking Part 3; personal = Speaking Part 1/2.
TOPICS = [
    ("TOPIC_EDUCATION", "Giáo dục", "Education", "social"),
    ("TOPIC_TECHNOLOGY", "Công nghệ", "Technology", "social"),
    ("TOPIC_ENVIRONMENT", "Môi trường", "Environment", "social"),
    ("TOPIC_HEALTH", "Sức khỏe", "Health", "social"),
    ("TOPIC_WORK", "Công việc", "Work", "social"),
    ("TOPIC_SOCIETY", "Chính phủ và xã hội", "Government and society", "social"),
    ("TOPIC_GLOBALISATION", "Toàn cầu hóa", "Globalisation", "social"),
    ("TOPIC_CRIME", "Tội phạm", "Crime", "social"),
    ("TOPIC_HOMETOWN", "Quê hương và nơi ở", "Hometown and home", "personal"),
    ("TOPIC_HOBBIES", "Sở thích và thời gian rảnh", "Hobbies and free time", "personal"),
    ("TOPIC_TRAVEL", "Du lịch và địa điểm", "Travel and places", "personal"),
    ("TOPIC_PEOPLE", "Con người và các mối quan hệ", "People and relationships", "personal"),
]

# ---------------------------------------------------------------------------------------------------------------
# Band descriptors: short paraphrases of the public descriptors (not quotations), band 5-8 for every criterion.
# CRITERION: {band: (summary_en, summary_vi, [required SubSkills])}. A required SubSkill must belong to the criterion.
DESCRIPTORS = {
    "CRIT_W_TA": {
        5: ("Generally addresses the task; recounts details mechanically with no clear overview; key features "
            "not adequately covered.",
            "Đáp ứng đề ở mức chung; liệt kê chi tiết máy móc, không có tổng quan rõ; chưa nêu đủ đặc điểm chính.",
            ["SUB_KEY_FEATURES"]),
        6: ("Addresses the requirements; presents an overview with appropriately selected information; key "
            "features adequately highlighted, though some details may be irrelevant or inaccurate.",
            "Đáp ứng yêu cầu; có tổng quan và chọn thông tin hợp lý; nêu được đặc điểm chính nhưng có thể có chi "
            "tiết thừa hoặc chưa chính xác.",
            ["SUB_KEY_FEATURES", "SUB_OVERVIEW"]),
        7: ("Covers the requirements; clear overview of the main trends, differences or stages; key features "
            "clearly presented and highlighted but could be more fully extended.",
            "Đáp ứng đủ yêu cầu; tổng quan rõ về xu hướng, khác biệt hoặc các bước chính; đặc điểm chính được nêu "
            "rõ nhưng có thể mở rộng thêm.",
            ["SUB_OVERVIEW", "SUB_KEY_FEATURES"]),
        8: ("Covers all requirements sufficiently; presents, highlights and illustrates key features clearly and "
            "appropriately with accurate comparisons.",
            "Đáp ứng đầy đủ mọi yêu cầu; trình bày, làm nổi bật và minh họa đặc điểm chính rõ ràng, so sánh số "
            "liệu chính xác.",
            ["SUB_DATA_COMPARISON", "SUB_KEY_FEATURES"]),
    },
    "CRIT_W_TR": {
        5: ("Addresses the task only partially; a position is expressed but its development is not always clear; "
            "main ideas are limited and not sufficiently developed.",
            "Chỉ trả lời một phần đề; có quan điểm nhưng phát triển chưa rõ; ý chính ít và chưa được phát triển "
            "đủ.",
            ["SUB_TASK_ADDRESS", "SUB_POSITION"]),
        6: ("Addresses all parts of the task, some more fully than others; relevant position, though conclusions "
            "may be unclear or repetitive; some main ideas insufficiently developed.",
            "Trả lời đủ các phần của đề nhưng chưa đều; quan điểm phù hợp nhưng kết luận có thể chưa rõ; một số ý "
            "chưa được phát triển đủ.",
            ["SUB_TASK_ADDRESS", "SUB_POSITION"]),
        7: ("Addresses all parts of the task; a clear position throughout; main ideas extended and supported, "
            "though there may be a tendency to over-generalise.",
            "Trả lời đủ các phần; quan điểm rõ xuyên suốt; ý chính được mở rộng và có dẫn chứng, đôi khi còn khái "
            "quát quá mức.",
            ["SUB_POSITION", "SUB_IDEA_DEV"]),
        8: ("Sufficiently addresses all parts of the task; a well-developed response with relevant, extended and "
            "supported ideas.",
            "Trả lời đầy đủ mọi phần; bài phát triển tốt với ý liên quan, được mở rộng và có dẫn chứng.",
            ["SUB_IDEA_DEV", "SUB_TASK_ADDRESS"]),
    },
    "CRIT_W_CC": {
        5: ("Some organisation, but a lack of overall progression; cohesive devices inadequate, inaccurate or "
            "overused; paragraphing may be missing or inadequate.",
            "Có sắp xếp nhưng thiếu mạch phát triển chung; từ nối thiếu, sai hoặc lạm dụng; có thể không chia "
            "đoạn hoặc chia đoạn chưa hợp lý.",
            ["SUB_PARAGRAPHING", "SUB_LINKING"]),
        6: ("Information arranged coherently with clear overall progression; cohesive devices used effectively "
            "but cohesion may be faulty or mechanical; referencing not always clear.",
            "Sắp xếp mạch lạc, có mạch phát triển chung; dùng từ nối hiệu quả nhưng đôi khi máy móc; tham chiếu "
            "chưa luôn rõ.",
            ["SUB_LINKING", "SUB_PARAGRAPHING"]),
        7: ("Logically organises information with clear progression throughout; a range of cohesive devices used "
            "appropriately, with some under- or over-use; a clear central topic in each paragraph.",
            "Tổ chức ý logic, phát triển rõ xuyên suốt; dùng đa dạng phương tiện liên kết phù hợp; mỗi đoạn có "
            "một ý trung tâm rõ.",
            ["SUB_PROGRESSION", "SUB_REFERENCING", "SUB_LINKING"]),
        8: ("Sequences information and ideas logically; manages all aspects of cohesion well; uses paragraphing "
            "sufficiently and appropriately.",
            "Sắp xếp thông tin và ý logic; kiểm soát tốt mọi mặt của liên kết; chia đoạn đầy đủ và hợp lý.",
            ["SUB_PROGRESSION", "SUB_PARAGRAPHING", "SUB_REFERENCING"]),
    },
    "CRIT_W_LR": {
        5: ("A limited range of vocabulary, minimally adequate for the task; noticeable errors in spelling and "
            "word formation that may cause difficulty for the reader.",
            "Vốn từ hạn chế, vừa đủ cho đề; lỗi chính tả và cấu tạo từ dễ thấy, có thể gây khó hiểu.",
            ["SUB_SPELLING_WORDFORM", "SUB_WORD_CHOICE"]),
        6: ("An adequate range of vocabulary; attempts less common words with some inaccuracy; some spelling or "
            "word-formation errors that do not impede communication.",
            "Vốn từ đủ dùng; có thử dùng từ ít phổ biến nhưng còn sai; có lỗi chính tả hoặc cấu tạo từ nhưng "
            "không cản trở giao tiếp.",
            ["SUB_WORD_CHOICE", "SUB_PARAPHRASE", "SUB_SPELLING_WORDFORM"]),
        7: ("A sufficient range for flexibility and precision; uses less common items with some awareness of "
            "style and collocation; occasional errors in word choice, spelling or word formation.",
            "Vốn từ đủ để diễn đạt linh hoạt và chính xác; dùng từ ít phổ biến, có ý thức về văn phong và "
            "collocation; thỉnh thoảng sai chọn từ.",
            ["SUB_LESS_COMMON_VOCAB", "SUB_COLLOCATION", "SUB_REGISTER"]),
        8: ("A wide range of vocabulary used fluently and flexibly to convey precise meanings; skilful use of "
            "uncommon items with only occasional inaccuracies; rare spelling errors.",
            "Vốn từ rộng, dùng trôi chảy và linh hoạt để diễn đạt chính xác; dùng khéo từ ít phổ biến, chỉ "
            "thỉnh thoảng chưa chuẩn.",
            ["SUB_LESS_COMMON_VOCAB", "SUB_COLLOCATION", "SUB_WORD_CHOICE"]),
    },
    "CRIT_W_GRA": {
        5: ("A limited range of structures; complex sentences attempted but less accurate than simple ones; "
            "frequent grammatical errors that may cause some difficulty.",
            "Cấu trúc câu hạn chế; có thử câu phức nhưng kém chính xác hơn câu đơn; lỗi ngữ pháp thường xuyên, "
            "có thể gây khó hiểu.",
            ["SUB_VERB_TENSE", "SUB_AGREEMENT", "SUB_ARTICLE"]),
        6: ("A mix of simple and complex sentence forms; some errors in grammar and punctuation, but they rarely "
            "reduce communication.",
            "Kết hợp câu đơn và câu phức; có lỗi ngữ pháp và dấu câu nhưng hiếm khi ảnh hưởng đến ý.",
            ["SUB_COMPLEX_SENTENCE", "SUB_PUNCTUATION"]),
        7: ("A variety of complex structures; frequent error-free sentences; good control of grammar and "
            "punctuation, with a few errors.",
            "Dùng nhiều cấu trúc phức; nhiều câu không lỗi; kiểm soát tốt ngữ pháp và dấu câu, còn vài lỗi.",
            ["SUB_GRAMMAR_RANGE", "SUB_PUNCTUATION"]),
        8: ("A wide range of structures; the majority of sentences are error-free; only very occasional errors "
            "or inappropriacies.",
            "Cấu trúc rất đa dạng; phần lớn câu không lỗi; chỉ rất thỉnh thoảng có lỗi.",
            ["SUB_GRAMMAR_RANGE", "SUB_COMPLEX_SENTENCE"]),
    },
    "CRIT_S_FC": {
        5: ("Usually keeps going, but relies on repetition, self-correction or slow speech; may overuse certain "
            "discourse markers; complex communication causes fluency problems.",
            "Thường duy trì được lời nói nhưng phải lặp lại, tự sửa hoặc nói chậm; hay lạm dụng một số từ nối; "
            "ý phức tạp làm giảm độ trôi chảy.",
            ["SUB_DISCOURSE_MARKER"]),
        6: ("Willing to speak at length, though coherence may be lost at times through repetition, "
            "self-correction or hesitation; a range of discourse markers, not always used appropriately.",
            "Sẵn sàng nói dài nhưng đôi lúc mất mạch vì lặp lại, tự sửa hoặc ngập ngừng; dùng nhiều từ nối nhưng "
            "chưa luôn phù hợp.",
            ["SUB_ANSWER_EXTEND", "SUB_DISCOURSE_MARKER"]),
        7: ("Speaks at length without noticeable effort or loss of coherence; some language-related hesitation; "
            "discourse markers used with some flexibility.",
            "Nói dài không gắng sức và không mất mạch; đôi khi ngập ngừng để tìm từ; dùng từ nối khá linh hoạt.",
            ["SUB_FLUENCY", "SUB_ANSWER_EXTEND"]),
        8: ("Speaks fluently with only occasional repetition or self-correction; hesitation is usually about "
            "content, not language; topics developed coherently.",
            "Nói trôi chảy, chỉ thỉnh thoảng lặp hoặc tự sửa; ngập ngừng chủ yếu để nghĩ ý chứ không phải tìm từ; "
            "phát triển chủ đề mạch lạc.",
            ["SUB_FLUENCY"]),
    },
    "CRIT_S_LR": {
        5: ("Talks about familiar and unfamiliar topics with limited flexibility of vocabulary; attempts to "
            "paraphrase with mixed success.",
            "Nói được về chủ đề quen và lạ nhưng vốn từ kém linh hoạt; có thử diễn đạt lại nhưng lúc được lúc "
            "không.",
            ["SUB_WORD_CHOICE"]),
        6: ("Vocabulary wide enough to discuss topics at length and make meaning clear despite inappropriacies; "
            "generally paraphrases successfully.",
            "Vốn từ đủ để nói dài và làm rõ ý dù có chỗ chưa phù hợp; nhìn chung diễn đạt lại được.",
            ["SUB_WORD_CHOICE", "SUB_PARAPHRASE"]),
        7: ("Uses vocabulary flexibly on a variety of topics; some less common and idiomatic items with "
            "awareness of style and collocation; paraphrases effectively.",
            "Dùng từ linh hoạt cho nhiều chủ đề; có từ ít phổ biến và thành ngữ, có ý thức về văn phong và "
            "collocation; diễn đạt lại hiệu quả.",
            ["SUB_LESS_COMMON_VOCAB", "SUB_COLLOCATION", "SUB_REGISTER", "SUB_PARAPHRASE"]),
        8: ("A wide vocabulary used readily and flexibly to convey precise meaning; less common and idiomatic "
            "vocabulary used skilfully, with occasional inaccuracies.",
            "Vốn từ rộng, dùng dễ dàng và linh hoạt để diễn đạt chính xác; dùng khéo từ ít phổ biến và thành "
            "ngữ.",
            ["SUB_LESS_COMMON_VOCAB", "SUB_COLLOCATION"]),
    },
    "CRIT_S_GRA": {
        5: ("Basic sentence forms with reasonable accuracy; a limited range of complex structures that usually "
            "contain errors.",
            "Câu cơ bản khá chính xác; ít cấu trúc phức và thường có lỗi.",
            ["SUB_VERB_TENSE", "SUB_AGREEMENT"]),
        6: ("A mix of simple and complex structures with limited flexibility; frequent mistakes with complex "
            "structures that rarely cause comprehension problems.",
            "Kết hợp câu đơn và câu phức nhưng chưa linh hoạt; hay sai ở câu phức nhưng hiếm khi gây khó hiểu.",
            ["SUB_COMPLEX_SENTENCE"]),
        7: ("A range of complex structures used with some flexibility; frequently error-free sentences, though "
            "some mistakes persist.",
            "Dùng nhiều cấu trúc phức khá linh hoạt; nhiều câu không lỗi dù vẫn còn một số lỗi.",
            ["SUB_GRAMMAR_RANGE", "SUB_COMPLEX_SENTENCE"]),
        8: ("A wide range of structures used flexibly; the majority of sentences error-free, with only very "
            "occasional inappropriacies or non-systematic errors.",
            "Cấu trúc đa dạng, dùng linh hoạt; phần lớn câu không lỗi, chỉ rất thỉnh thoảng sai.",
            ["SUB_GRAMMAR_RANGE"]),
    },
    "CRIT_S_P": {
        5: ("Shows the positive features of band 4 and some, but not all, of band 6: individual sounds are often "
            "unclear and reduce understanding.",
            "Có các điểm tốt của band 4 và một phần band 6: nhiều âm đọc chưa rõ, làm giảm khả năng hiểu.",
            ["SUB_SOUND"]),
        6: ("Uses a range of pronunciation features with mixed control; generally understood, though "
            "mispronounced words or sounds reduce clarity at times.",
            "Dùng nhiều đặc điểm phát âm nhưng kiểm soát chưa đều; nhìn chung hiểu được, đôi khi đọc sai từ hoặc "
            "âm làm giảm độ rõ.",
            ["SUB_SOUND", "SUB_WORD_STRESS"]),
        7: ("Shows all the positive features of band 6 and some, but not all, of band 8: stress and intonation "
            "used with growing control.",
            "Có mọi điểm tốt của band 6 và một phần band 8: kiểm soát trọng âm và ngữ điệu tốt hơn.",
            ["SUB_WORD_STRESS", "SUB_INTONATION"]),
        8: ("A wide range of pronunciation features used flexibly with only occasional lapses; easy to "
            "understand throughout; the first-language accent has minimal effect.",
            "Dùng linh hoạt nhiều đặc điểm phát âm, chỉ thỉnh thoảng sai; dễ hiểu suốt bài nói; giọng tiếng mẹ "
            "đẻ ảnh hưởng rất ít.",
            ["SUB_INTONATION", "SUB_CONNECTED_SPEECH"]),
    },
}

# Topic of the Writing/Speaking prompts already in Postgres (exercises.content.topic), so that later the system can
# group Lexical Resource results by topic. Prompts without a fitting topic are left out.
EXERCISE_TOPICS = {
    "40000000-0000-0000-0000-000000003001": "TOPIC_EDUCATION",      # online learning
    "40000000-0000-0000-0000-000000000001": "TOPIC_SOCIETY",        # rural people moving to cities
    "40000000-0000-0000-0000-000000000002": "TOPIC_HEALTH",         # euthanasia
    "40000000-0000-0000-0000-000000000003": "TOPIC_SOCIETY",        # young people living alone
    "40000000-0000-0000-0000-000000000004": "TOPIC_GLOBALISATION",  # imported food
    "40000000-0000-0000-0000-000000000005": "TOPIC_SOCIETY",        # richer but less happy
    "40000000-0000-0000-0000-000000000006": "TOPIC_HEALTH",         # lack of sleep
    "40000000-0000-0000-0000-000000000007": "TOPIC_ENVIRONMENT",    # freshwater
    "40000000-0000-0000-0000-000000000008": "TOPIC_EDUCATION",      # children's group activities
    "40000000-0000-0000-0000-000000000009": "TOPIC_GLOBALISATION",  # holidays at home or abroad
    "40000000-0000-0000-0000-000000000010": "TOPIC_TECHNOLOGY",     # online shopping
    "40000000-0000-0000-0000-000000000011": "TOPIC_SOCIETY",        # falling birth rates
    "40000000-0000-0000-0000-000000000012": "TOPIC_SOCIETY",        # ageing population
    "40000000-0000-0000-0000-000000000013": "TOPIC_SOCIETY",        # old buildings knocked down
    "40000000-0000-0000-0000-000000000014": "TOPIC_WORK",           # the best manager
    "40000000-0000-0000-0000-000000000015": "TOPIC_ENVIRONMENT",    # plastics and chemicals
    "40000000-0000-0000-0000-000000000016": "TOPIC_SOCIETY",        # young people in government
    "40000000-0000-0000-0000-000000004001": "TOPIC_HOMETOWN",       # Part 1 hometown
    "40000000-0000-0000-0000-000000004002": "TOPIC_TRAVEL",         # Part 2 a memorable trip
    "40000000-0000-0000-0000-000000004003": "TOPIC_GLOBALISATION",  # Part 3 tourism and local culture
    "40000000-0000-0000-0000-000000005003": "TOPIC_WORK",           # mock: remote work
    "40000000-0000-0000-0000-000000005004": "TOPIC_TECHNOLOGY",     # mock: AI in education
    "40000000-0000-0000-0000-000000005006": "TOPIC_TECHNOLOGY",     # mock: technology and relationships
    "40000000-0000-0000-0000-000000006003": "TOPIC_ENVIRONMENT",    # final: environmental responsibility
    "40000000-0000-0000-0000-000000006004": "TOPIC_HOBBIES",        # final: a skill you learned
}

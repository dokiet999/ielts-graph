"""Stretch tasks: for learners at band 6-7 who make few errors but do not yet show the band 7-8 features.
Each one contrasts a band 6 version with a band 7-8 version, then asks the learner to pick and produce the
stronger version. Linked by PRACTICES to the SubSkills that the band 7/8 descriptors REQUIRE."""
from dsl import fb, mc, res

INSTR = "Compare the two versions in the text, then answer the questions."


def stretch(id, name_vi, name_en, title, passage, questions, practices, targets=()):
    return res(id, "stretch", f"Nâng band: {name_vi}", f"Band 7+ stretch: {name_en}", (6, 8),
               f"Band 7+ Stretch - {title}", INSTR, questions, passage=passage, practices=practices,
               targets=list(targets))


RESOURCES = [
    stretch("RES_STRETCH_W_LR_01", "từ vựng chính xác hơn", "more precise vocabulary", "Precise Vocabulary", (
        "From band 6 to band 7: vocabulary", [
            ("Band 6", "Air pollution is a big problem in many cities. It is very bad for people's health and the "
                       "government should do more things to stop it."),
            ("Band 7+", "Air pollution has become a pressing issue in many cities. It poses a serious threat to "
                        "public health, so governments should take decisive action to curb it."),
            "Bản band 7 thay từ chung chung (big, very bad, do more things) bằng từ chính xác và collocation tự "
            "nhiên (pressing issue, pose a threat, take decisive action, curb).",
        ]), [
        mc("Which phrase replaces \"a big problem\" in the band 7 version?", [
            "a pressing issue", "a large trouble", "a huge thing"], 0, "\"a pressing issue\"."),
        mc("\"It poses a serious ______ to public health.\"", ["threat", "danger make", "harm do"], 0,
           "Collocation: pose a threat."),
        mc("Which verb means \"stop or limit\" in a formal way?", ["curb", "cut off fun", "close"], 0, "\"curb\"."),
        mc("Upgrade: \"Many people think this is very important.\"", [
            "This is widely regarded as crucial.", "Many many people think it is very very important.",
            "This is important thing."], 0, "\"widely regarded as crucial\" chính xác hơn."),
        fb("Governments should take ______ action to reduce traffic. (one word: strong and quick)",
           ["decisive", "immediate", "urgent", "swift"], "\"take decisive action\"."),
    ], ["SUB_LESS_COMMON_VOCAB", "SUB_COLLOCATION"]),

    stretch("RES_STRETCH_W_GRA_01", "cấu trúc câu đa dạng", "a wider range of structures", "Grammatical Range", (
        "From band 6 to band 7: grammar", [
            ("Band 6", "Many people move to cities. They want better jobs. Cities become crowded. This causes "
                       "problems."),
            ("Band 7+", "Drawn by better job prospects, many people move to cities, which has led to "
                        "overcrowding. Had governments invested more in rural areas, this problem might have been "
                        "avoided."),
            "Bản band 7 dùng mệnh đề phân từ (Drawn by...), mệnh đề quan hệ (which has led to...) và câu điều kiện "
            "đảo ngữ (Had governments invested...).",
        ]), [
        mc("Which structure opens the band 7 version?", [
            "A participle clause", "A question", "A passive infinitive"], 0, "\"Drawn by better job prospects\"."),
        mc("Combine: \"Cities grow fast. This causes housing shortages.\"", [
            "Cities grow fast, which causes housing shortages.", "Cities grow fast, this causes housing shortages.",
            "Cities grow fast which, causes shortages."], 0, "Mệnh đề quan hệ \"which\" thay cho \"this\"."),
        mc("\"Had governments invested more...\" means ______.", [
            "If governments had invested more", "Governments have invested more", "Governments will invest more"], 0,
           "Đảo ngữ của câu điều kiện loại 3."),
        mc("Which sentence uses a cleft structure for emphasis?", [
            "What matters most is access to education.", "Access to education matters.",
            "Education is access."], 0, "\"What matters most is...\" nhấn mạnh."),
        fb("______ by the high cost of living, many young people live with their parents. (one word, from "
           "\"force\")", ["Forced"], "Mệnh đề phân từ bị động: Forced by..."),
    ], ["SUB_GRAMMAR_RANGE"]),

    stretch("RES_STRETCH_W_CC_01", "mạch lập luận chặt chẽ", "tighter progression", "Progression and Cohesion", (
        "From band 6 to band 7: coherence", [
            ("Band 6", "Firstly, online learning is cheap. Secondly, it is flexible. Moreover, students can study "
                       "at home. Furthermore, it saves time."),
            ("Band 7+", "The main appeal of online learning is its flexibility. Because lectures can be watched at "
                        "any time, working adults can study without giving up their jobs. This flexibility also "
                        "cuts costs, since students no longer need to travel or pay for accommodation."),
            "Bản band 6 liệt kê ý bằng từ nối máy móc. Bản band 7 có một ý trung tâm (flexibility), các câu sau "
            "phát triển ý đó và tham chiếu lại (This flexibility).",
        ]), [
        mc("What is the main weakness of the band 6 version?", [
            "Ideas are listed with mechanical linkers", "Grammar errors", "It is too long"], 0,
           "Liệt kê ý với Firstly, Secondly, Moreover, Furthermore."),
        mc("What is the central idea of the band 7 paragraph?", ["Cost", "Flexibility", "Accommodation"], 1,
           "Đoạn văn xoay quanh flexibility."),
        mc("\"This flexibility also cuts costs\" is an example of ______.", [
            "referencing back to the previous idea", "a new topic", "a conclusion"], 0,
           "Tham chiếu lại ý trước để nối câu."),
        mc("Which paragraph plan shows clear progression?", [
            "Idea A, idea B, idea C with no connection",
            "One main idea, explained, then its consequence",
            "Many ideas in one sentence"], 1, "Một ý chính được phát triển và dẫn đến hệ quả."),
        fb("Replace \"Moreover, it saves time\" with a referencing phrase: \"______ flexibility also saves time.\" "
           "(one word)", ["This"], "\"This flexibility\" nối lại ý trước."),
    ], ["SUB_PROGRESSION", "SUB_REFERENCING"]),

    stretch("RES_STRETCH_W_TR_01", "ý được mở rộng và có dẫn chứng", "extended and supported ideas",
            "Developing Ideas Fully", (
        "From band 6 to band 7: task response", [
            ("Band 6", "Advertising is bad for children. It makes them want many things. Parents have problems "
                       "because of it."),
            ("Band 7+", "Advertising aimed at children can be harmful because young viewers often cannot tell "
                        "persuasion from information. A child who sees the same toy advertised daily is likely to "
                        "pester their parents for it, which can create tension in low-income families."),
            "Bản band 7 giải thích vì sao (cannot tell persuasion from information), có ví dụ cụ thể và hệ quả, "
            "đồng thời dùng từ giới hạn (can be, often, is likely to) thay vì khẳng định tuyệt đối.",
        ]), [
        mc("What does the band 7 version add after the main idea?", [
            "An explanation and a specific example", "A new topic", "A quotation"], 0, "Giải thích và ví dụ cụ thể."),
        mc("Which phrase limits the claim?", ["can be harmful", "is bad", "always"], 0,
           "\"can be\" tránh khẳng định tuyệt đối."),
        mc("Which sentence is the best extension of \"Homework is useful\"?", [
            "Homework is very very useful for all students.",
            "It allows students to practise new skills independently, which helps them remember what they learnt.",
            "Teachers give homework."], 1, "Giải thích cơ chế và lợi ích."),
        mc("A band 8 essay differs from band 7 mainly because ideas are ______.", [
            "more numerous", "well developed and fully supported", "longer words"], 1,
           "Band 8: ý được phát triển tốt và có dẫn chứng đầy đủ."),
        fb("A child who sees an advert daily is ______ to ask for the toy. (one word: probably will)", ["likely"],
           "\"is likely to\"."),
    ], ["SUB_IDEA_DEV"]),

    stretch("RES_STRETCH_W1_01", "so sánh số liệu Task 1", "Task 1 comparisons", "Task 1 Comparisons", (
        "From band 6 to band 7: Task 1", [
            ("Band 6", "In 2000, coffee was 40%. Tea was 30%. Juice was 20%. In 2020, coffee was 60%, tea was 20% "
                       "and juice was 15%."),
            ("Band 7+", "Coffee was the most popular drink throughout the period, and its share rose from 40% to "
                        "60%. By contrast, both tea and juice became less popular, with tea falling by a third "
                        "to 20%."),
            "Bản band 7 chọn xu hướng chính, so sánh các hạng mục với nhau (By contrast) và tính tỷ lệ thay đổi "
            "(by a third), thay vì đọc lại từng số.",
        ]), [
        mc("What does the band 7 version do that band 6 does not?", [
            "Compares categories and trends", "Lists more numbers", "Gives an opinion"], 0, "So sánh xu hướng."),
        mc("Tea fell from 30% to 20%. This is a fall of ______.", ["a third", "a half", "a quarter"], 0,
           "10 là một phần ba của 30."),
        mc("Which phrase introduces a contrasting trend?", ["By contrast,", "In addition,", "For example,"], 0,
           "\"By contrast\" giới thiệu xu hướng ngược lại."),
        mc("Which sentence is the strongest overview?", [
            "Overall, coffee remained dominant and grew, while the other drinks declined.",
            "Overall, coffee was 60% in 2020.", "Overall, there are three drinks."], 0,
           "Overview nêu xu hướng chính và sự đối lập."),
        fb("Coffee's share rose from 40% to 60%, an increase of ______ percentage points. (number)", ["20", "twenty"],
           "60 - 40 = 20 điểm phần trăm."),
    ], ["SUB_DATA_COMPARISON", "SUB_OVERVIEW"], targets=["QT_W1_BAR", "QT_W1_LINE", "QT_W1_TABLE"]),

    stretch("RES_STRETCH_S_FC_01", "trả lời Part 3 dài và mạch lạc", "longer coherent Part 3 answers",
            "Extended Part 3 Answers", (
        "From band 6 to band 7: speaking at length", [
            ("Band 6", "Yes, I think technology is good for old people. They can call their family. It is useful."),
            ("Band 7+", "On the whole, yes. The obvious benefit is staying in touch: my grandmother video-calls my "
                        "aunt in Australia every week, which she could never have done twenty years ago. Having "
                        "said that, a lot of older people find smartphones confusing, so I think there should be "
                        "more classes to help them."),
            "Bản band 7 có câu trả lời, lý do, ví dụ cá nhân, ý đối lập (Having said that) và đề xuất, nói liền "
            "mạch mà không gắng sức.",
        ]), [
        mc("Which element appears in the band 7 answer but not in band 6?", [
            "A personal example and a contrasting point", "A shorter answer", "Only the word \"yes\""], 0,
           "Ví dụ cá nhân và ý đối lập."),
        mc("\"Having said that\" is used to ______.", ["add a contrasting point", "give an example", "finish"], 0,
           "Giới thiệu ý đối lập."),
        mc("Roughly how long is a good Part 3 answer?", ["5 seconds", "30-60 seconds", "5 minutes"], 1,
           "Khoảng 4-6 câu, 30-60 giây."),
        mc("Which is the best structure for a Part 3 answer?", [
            "Answer, reason, example, other side or result", "Answer only", "Example only"], 0,
           "Trả lời, lý do, ví dụ, mặt khác hoặc kết quả."),
        fb("\"On the ______, yes.\" (one word: generally)", ["whole"], "\"On the whole\" = nhìn chung."),
    ], ["SUB_FLUENCY", "SUB_ANSWER_EXTEND"], targets=["QT_S_PART3"]),

    stretch("RES_STRETCH_S_LR_01", "từ vựng tự nhiên khi nói", "natural spoken vocabulary", "Spoken Vocabulary", (
        "From band 6 to band 7: spoken vocabulary", [
            ("Band 6", "I like my hometown very much. It is very beautiful and very peaceful. The food is very "
                       "good."),
            ("Band 7+", "I'm really fond of my hometown. It's a laid-back coastal town, so life moves at a much "
                        "slower pace, and the seafood is out of this world."),
            "Bản band 7 dùng cụm tự nhiên khi nói (be fond of, laid-back, at a slower pace, out of this world) "
            "thay vì lặp \"very\". Thành ngữ phải dùng đúng ngữ cảnh, không nhồi nhét.",
        ]), [
        mc("Which phrase means \"relaxed and calm\"?", ["laid-back", "laid-off", "back-laid"], 0, "\"laid-back\"."),
        mc("\"The seafood is out of this world\" means it is ______.", ["excellent", "imported", "strange"], 0,
           "\"out of this world\" = tuyệt vời."),
        mc("Which phrase is natural in speaking?", [
            "I'm really into photography.", "I am into the photography very much.", "Photography is into me."], 0,
           "\"be into something\" = rất thích."),
        mc("What is the risk of using many idioms?", [
            "They may sound forced or be used wrongly", "They are always wrong", "Examiners cannot understand them"], 0,
           "Thành ngữ dùng sai ngữ cảnh làm giảm điểm."),
        fb("I'm really ______ of my hometown. (one word: like a lot)", ["fond"], "\"be fond of\"."),
    ], ["SUB_LESS_COMMON_VOCAB", "SUB_REGISTER"], targets=["QT_S_PART1", "QT_S_PART2"]),

    stretch("RES_STRETCH_S_GRA_01", "cấu trúc phức khi nói", "complex structures in speech", "Spoken Grammar", (
        "From band 6 to band 7: spoken grammar", [
            ("Band 6", "I learned to swim when I was ten. My father taught me. It was difficult. Now I swim every "
                       "week."),
            ("Band 7+", "I learned to swim when I was about ten, which was quite late compared to my friends. If my "
                        "father hadn't been so patient, I'd probably have given up, but now I've been swimming "
                        "every week for years."),
            "Bản band 7 kết hợp mệnh đề quan hệ, câu điều kiện loại 3 và hiện tại hoàn thành tiếp diễn, nhưng vẫn "
            "tự nhiên như khi nói.",
        ]), [
        mc("\"If my father hadn't been so patient, I'd probably have given up\" is a ______ conditional.", [
            "third", "first", "zero"], 0, "Câu điều kiện loại 3: giả định về quá khứ."),
        mc("\"I've been swimming every week for years\" uses the ______.", [
            "present perfect continuous", "past simple", "future"], 0, "have been + V-ing."),
        mc("Which sentence adds a relative clause naturally?", [
            "I started at ten, which was quite late.", "I started at ten, it was late.", "I started at ten which late."],
           0, "\"which\" thay cho cả mệnh đề trước."),
        mc("Which is more typical of band 7 speaking?", [
            "A mix of simple and complex sentences used flexibly", "Only very short sentences",
            "Memorised long sentences"], 0, "Kết hợp linh hoạt câu đơn và câu phức."),
        fb("I ______ been living here since 2015. (one word)", ["have", "'ve"], "Hiện tại hoàn thành tiếp diễn."),
    ], ["SUB_GRAMMAR_RANGE"], targets=["QT_S_PART2"]),
]

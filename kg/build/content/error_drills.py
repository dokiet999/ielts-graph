"""Drills for the new KG v1 error types, and strategies for the Writing errors that a drill cannot fix
(spelling slips, under length, off topic)."""
from dsl import fb, mc, res

DRILL = "Choose the correct answer or write the missing word."
STRATEGY = "Read the strategies, then answer the questions."

RESOURCES = [
    res("RES_G_VERB_FORM_01", "drill", "Bài tập dạng động từ", "Verb form exercise", (5, 7),
        "Grammar Drill - Verb Forms", DRILL, [
            mc("Many students enjoy ______ in groups.", ["work", "to work", "working"], 2, "\"enjoy\" + V-ing."),
            mc("The government has decided ______ taxes.", ["raise", "to raise", "raising"], 1, "\"decide\" + to V."),
            mc("Children must ______ how to swim.", ["learn", "to learn", "learning"], 0,
               "Sau \"must\" là động từ nguyên mẫu."),
            mc("The bridge was ______ in 1990.", ["build", "built", "building"], 1, "Bị động: was + V3."),
            fb("I suggest ______ (take) the train instead of driving. (one word)", ["taking"], "\"suggest\" + V-ing."),
            fb("Smoking is not allowed ______ (protect) public health. (two words: to + verb)", ["to protect"],
               "To V chỉ mục đích."),
        ], practices=["SUB_VERB_TENSE"], fixes=["ERR_VERB_FORM"]),

    res("RES_G_WORD_ORDER_01", "drill", "Bài tập trật tự từ", "Word order exercise", (4, 6),
        "Grammar Drill - Word Order", DRILL, [
            mc("Choose the correct sentence.", [
                "She speaks very well English.", "She speaks English very well.", "She very well speaks English."], 1,
               "Tân ngữ đứng ngay sau động từ, trạng từ đứng sau."),
            mc("Choose the correct sentence.", [
                "Can you tell me where is the station?", "Can you tell me where the station is?",
                "Can you tell me the station where is?"], 1, "Câu hỏi gián tiếp: chủ ngữ + động từ."),
            mc("Choose the correct sentence.", [
                "They always are late.", "They are always late.", "Always they are late."], 1,
               "Trạng từ tần suất đứng sau \"be\"."),
            mc("Choose the correct sentence.", [
                "a beautiful old house", "an old beautiful house", "a house beautiful old"], 0,
               "Tính từ ý kiến (beautiful) đứng trước tính từ tuổi (old)."),
            mc("Choose the correct sentence.", [
                "I have never been to Japan.", "I have been never to Japan.", "Never I have been to Japan."], 0,
               "\"never\" đứng giữa trợ động từ và động từ chính."),
            fb("I don't know what time the film ______. (starts / does start)", ["starts"],
               "Câu hỏi gián tiếp không dùng trợ động từ \"does\"."),
        ], practices=["SUB_COMPLEX_SENTENCE"], fixes=["ERR_WORD_ORDER"]),

    res("RES_L_REGISTER_01", "drill", "Bài tập văn phong học thuật", "Academic register exercise", (6, 7),
        "Vocabulary Drill - Academic Style", DRILL, [
            mc("Choose the more formal word: \"Lots of people\" → ______ people.", ["A great many", "Tons of", "Loads of"],
               0, "\"A great many\" trang trọng hơn."),
            mc("Choose the more formal verb: \"get better\" → ______.", ["improve", "get gooder", "go up good"], 0,
               "\"improve\"."),
            mc("Which sentence suits an academic essay?", [
                "Kids these days are glued to their phones.",
                "Many young people spend a considerable amount of time on their phones.",
                "Kids are like, always on phones."], 1, "Câu B trang trọng, không dùng từ lóng."),
            mc("Formal version of \"find out\":", ["discover", "look out", "find in"], 0, "\"discover\"."),
            fb("Formal version of \"a lot of\": a large ______ of people. (one word)", ["number"],
               "\"a large number of\" với danh từ đếm được."),
            fb("Formal version of \"can't\": ______. (one word)", ["cannot"], "Không viết tắt trong bài học thuật."),
        ], practices=["SUB_REGISTER"], fixes=["ERR_INFORMAL_STYLE"]),

    res("RES_W2_SUPPORT_01", "drill", "Bài tập dẫn chứng tránh khái quát quá mức", "Supporting ideas without "
        "over-generalising", (6, 7), "Writing Task 2 Drill - Supporting Ideas", DRILL, [
            mc("Which sentence avoids over-generalising?", [
                "Everyone prefers online shopping.", "Many people now prefer online shopping.",
                "Nobody goes to shops any more."], 1, "\"Many people\" là nhận định có giới hạn."),
            mc("Which is the most convincing support for \"Exercise improves mental health\"?", [
                "Everybody knows this.", "Studies show that regular walking can reduce stress.",
                "It is always true."], 1, "Dẫn chứng cụ thể thuyết phục hơn khẳng định chung."),
            mc("Which word softens a claim?", ["always", "tend to", "never"], 1, "\"tend to\" giảm mức tuyệt đối."),
            mc("\"Technology makes people lonely.\" Which revision is more precise?", [
                "Technology always makes everyone lonely.",
                "Heavy use of social media can make some people feel isolated.",
                "Technology is bad."], 1, "Câu B giới hạn đối tượng và mức độ."),
            fb("Young people ______ to spend more time online than older people. (one word)", ["tend"],
               "\"tend to\" giúp nhận định chính xác hơn."),
            fb("______ example, in Finland, homework is limited. (one word)", ["For"], "\"For example\" để đưa ví dụ."),
        ], practices=["SUB_IDEA_DEV"], fixes=["ERR_OVERGENERALISE"]),

    res("RES_W_PROOFREAD_STRAT_01", "strategy", "Mẹo soát bài trước khi nộp", "Proofreading strategy", (4, 7),
        "Writing Strategy - Checking Your Essay", STRATEGY, [
            mc("How many minutes should you keep for checking?", ["0", "2-3", "15"], 1, "Để 2-3 phút soát bài."),
            mc("What is the minimum length of Task 2?", ["150 words", "250 words", "400 words"], 1, "Task 2: 250 từ."),
            mc("What is the minimum length of Task 1?", ["150 words", "250 words", "100 words"], 0, "Task 1: 150 từ."),
            mc("Which way of checking word count is fastest?", [
                "Count every word one by one", "Count words in one line and multiply by the number of lines",
                "Guess"], 1, "Đếm số từ trung bình một dòng rồi nhân số dòng."),
            fb("Common spelling mistake: \"enviroment\" should be \"______\". (one word)", ["environment"],
               "environment có chữ n trước m: en-vi-ron-ment."),
        ], passage=("Strategies: check before you finish", [
            "Lỗi chính tả lẻ tẻ và bài thiếu số từ thường không do thiếu kiến thức mà do thiếu thời gian soát. "
            "Một bài luyện ngữ pháp không sửa được, nhưng một thói quen soát bài thì sửa được.",
            ("1", "Chia thời gian: Task 1 khoảng 20 phút, Task 2 khoảng 40 phút, trong đó 2-3 phút cuối để soát."),
            ("2", "Số từ tối thiểu: Task 1 150 từ, Task 2 250 từ. Bài thiếu từ bị trừ điểm Task Response."),
            ("3", "Soát theo danh sách: -s số nhiều, thì động từ, mạo từ, chính tả các từ hay sai (environment, "
                  "government, necessary, business)."),
            ("4", "Lập danh sách lỗi của riêng bạn từ các bài đã chấm và soát đúng các lỗi đó."),
        ]), practices=["SUB_SPELLING_WORDFORM", "SUB_TASK_ADDRESS"], fixes=["ERR_SPELLING", "ERR_UNDER_LENGTH"]),

    res("RES_W2_QUESTION_STRAT_01", "strategy", "Mẹo phân tích đề Task 2", "Analysing a Task 2 question", (4, 6),
        "Writing Strategy - Analysing the Question", STRATEGY, [
            mc("\"Some people think that children should start school at age 4.\" What is the topic?", [
                "Education in general", "The age children should start school", "Children's health"], 1,
               "Chủ đề cụ thể là độ tuổi đi học, không phải giáo dục nói chung."),
            mc("Which plan is off topic for \"Should university education be free?\"", [
                "Free education helps poor students",
                "The cost of primary school uniforms",
                "Taxes needed to pay for free universities"], 1, "Đồng phục tiểu học nằm ngoài đề đại học."),
            mc("\"What are the causes? What can be done?\" How many parts must you answer?", ["1", "2", "3"], 1,
               "Hai câu hỏi: nguyên nhân và giải pháp."),
            mc("When should you analyse the question?", [
                "Before writing, in the first 3-5 minutes", "After finishing", "Never"], 0,
               "Phân tích đề và lập dàn ý trước khi viết."),
            fb("Underline the ______ words of the question, such as \"children\" or \"in cities\". (one word)",
               ["key"], "Gạch chân từ khóa để giữ đúng phạm vi đề."),
        ], passage=("Strategies: stay on topic", [
            "Lạc đề thường không do thiếu ngữ pháp mà do đọc đề vội. Dành 3-5 phút đầu để phân tích đề.",
            ("1", "Tìm chủ đề chung (education) và phạm vi cụ thể (the age children start school)."),
            ("2", "Gạch chân từng câu hỏi; mỗi câu hỏi cần ít nhất một đoạn thân bài."),
            ("3", "Viết dàn ý một dòng cho mỗi đoạn, kiểm tra xem từng ý có trả lời đúng câu hỏi không."),
            ("4", "Khi viết xong mỗi đoạn, đọc lại câu hỏi một lần nữa."),
        ]), practices=["SUB_TASK_ADDRESS"], fixes=["ERR_OFF_TOPIC", "ERR_PARTIAL_ANSWER"]),
]

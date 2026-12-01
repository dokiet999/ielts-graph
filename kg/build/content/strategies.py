"""Strategies per question type: how to plan and structure an answer for the Writing and Speaking question types
that had no Resource in v0 (TARGETS)."""
from dsl import fb, mc, res

INSTR = "Read the strategy, then answer the questions."


def strategy(id, name_vi, name_en, bands, title, passage, questions, practices, targets):
    return res(id, "strategy", f"Chiến lược: {name_vi}", f"Strategy: {name_en}", bands, f"Strategy - {title}", INSTR,
               questions, passage=passage, practices=practices, targets=targets)


RESOURCES = [
    strategy("RES_STRAT_W1_PIE_01", "Task 1 biểu đồ tròn", "Task 1 pie charts", (5, 7), "Task 1 Pie Charts", (
        "Pie charts: proportions, not trends", [
            "Biểu đồ tròn thể hiện tỷ lệ của một tổng thể. Nếu chỉ có một năm thì không có xu hướng; hãy so sánh "
            "phần lớn nhất, nhỏ nhất và các phần gần bằng nhau.",
            "Ngôn ngữ tỷ lệ: \"accounted for 40%\", \"made up a quarter\", \"the largest proportion\", \"just under "
            "a third\".",
            "Nếu có hai biểu đồ (hai năm), mô tả thay đổi giữa hai năm: \"the share of X rose from 20% to 35%\".",
            "Dàn bài: mở bài (paraphrase), overview (phần lớn nhất và thay đổi chính), 2 đoạn thân bài nhóm các "
            "phần theo độ lớn hoặc theo xu hướng.",
        ]), [
        mc("Rent ______ 35% of total spending.", ["accounted for", "accounted", "made of"], 0,
           "\"account for\" + tỷ lệ."),
        mc("25% can be described as ______.", ["a quarter", "a third", "a half"], 0, "25% = một phần tư."),
        mc("A single pie chart for one year shows ______.", ["proportions", "a trend over time", "a process"], 0,
           "Một biểu đồ tròn một năm chỉ có tỷ lệ, không có xu hướng."),
        mc("What should the overview of two pie charts mention?", [
            "The largest category and the main change", "Every percentage", "Your opinion"], 0,
           "Overview: phần lớn nhất và thay đổi chính."),
        fb("Food made ______ a quarter of the budget. (one word)", ["up"], "\"make up\" = chiếm."),
    ], ["SUB_KEY_FEATURES", "SUB_DATA_COMPARISON"], ["QT_W1_PIE"]),

    strategy("RES_STRAT_W1_PROCESS_01", "Task 1 quy trình", "Task 1 process diagrams", (5, 7), "Task 1 Process", (
        "Process diagrams", [
            "Đếm số bước và xác định điểm bắt đầu, điểm kết thúc để viết overview. Quy trình tự nhiên (vòng đời) "
            "có thể là một chu trình lặp lại.",
            "Dùng hiện tại đơn, chủ yếu là bị động: \"The leaves are picked, then they are dried.\"",
            "Từ chỉ trình tự: first, next, then, after that, once..., at the final stage, finally.",
            "Mô tả mọi bước; không có số liệu để so sánh nên điểm Task Achievement dựa vào việc nêu đủ và đúng "
            "trình tự các bước.",
        ]), [
        mc("Which tense is usually used for a manufacturing process?", [
            "Present simple passive", "Past continuous", "Future perfect"], 0, "Hiện tại đơn bị động."),
        mc("What should a process overview include?", [
            "Number of stages and start/end points", "Figures and percentages", "Your opinion"], 0,
           "Số bước, điểm đầu và điểm cuối."),
        mc("Which word shows the last step?", ["Finally", "Firstly", "Meanwhile"], 0, "\"Finally\"."),
        mc("A natural cycle (e.g. a frog's life) ______.", [
            "may repeat from the end back to the start", "has no stages", "must have figures"], 0,
           "Chu trình tự nhiên lặp lại."),
        fb("The bottles ______ (wash) and then filled. (two words, passive)", ["are washed"],
           "Bị động hiện tại: are washed."),
    ], ["SUB_KEY_FEATURES", "SUB_OVERVIEW"], ["QT_W1_PROCESS"]),

    strategy("RES_STRAT_W1_MAP_01", "Task 1 bản đồ", "Task 1 maps", (5, 7), "Task 1 Maps", (
        "Maps: describing changes in a place", [
            "Đề bản đồ thường so sánh một khu vực ở hai thời điểm. Overview nêu thay đổi lớn nhất, ví dụ \"the "
            "village became more urbanised, with farmland replaced by housing\".",
            "Ngôn ngữ thay đổi: \"was demolished\", \"was replaced by\", \"was converted into\", \"was extended\", "
            "\"a new road was built\".",
            "Ngôn ngữ vị trí: \"to the north of\", \"in the south-east corner\", \"next to\", \"opposite\", "
            "\"along the river\".",
            "Dùng quá khứ đơn bị động cho thay đổi đã xảy ra, \"will be\" hoặc \"is planned to be\" cho kế hoạch.",
        ]), [
        mc("The old factory ______ to make way for flats.", ["was demolished", "demolished", "is demolishing"], 0,
           "Bị động quá khứ: was demolished."),
        mc("The school is in the top right of the map. It is in the ______ corner.", [
            "north-east", "south-west", "north-west"], 0, "Góc trên bên phải là đông bắc."),
        mc("For a planned future change, use ______.", [
            "is planned to be built", "was built", "builds"], 0, "Kế hoạch tương lai."),
        mc("What is a good overview for a map task?", [
            "The most significant overall change", "The colour of each building", "Every street name"], 0,
           "Overview nêu thay đổi lớn nhất."),
        fb("The farmland was ______ into a car park. (one word: changed in use)", ["converted", "turned"],
           "\"was converted into\"."),
    ], ["SUB_KEY_FEATURES", "SUB_OVERVIEW"], ["QT_W1_MAP"]),

    strategy("RES_STRAT_W1_MIXED_01", "Task 1 nhiều biểu đồ", "Task 1 mixed charts", (6, 7), "Task 1 Mixed Charts", (
        "Two different charts", [
            "Đề kết hợp (ví dụ một biểu đồ cột và một bảng) yêu cầu nêu đặc điểm chính của cả hai và, nếu có, "
            "mối liên hệ giữa chúng.",
            "Overview nên có một ý cho mỗi biểu đồ: \"Overall, X was the most common..., while the table shows "
            "that...\"",
            "Thường viết một đoạn thân bài cho mỗi biểu đồ. Không cần mô tả mọi số liệu, chỉ chọn số nổi bật.",
            "Phân bổ thời gian: vẫn 20 phút và khoảng 170-190 từ; ưu tiên chọn lọc thay vì liệt kê.",
        ]), [
        mc("How should the overview of mixed charts be written?", [
            "One main point from each chart", "Details from the first chart only", "An opinion"], 0,
           "Một ý chính cho mỗi biểu đồ."),
        mc("How many body paragraphs are typical?", ["One per chart", "One per number", "None"], 0,
           "Thường một đoạn cho mỗi biểu đồ."),
        mc("What is the main risk with mixed charts?", [
            "Trying to describe every figure", "Writing too few words", "Using the passive"], 0,
           "Cố mô tả mọi số liệu làm bài dài và thiếu chọn lọc."),
        mc("Linking the charts: \"______ the bar chart shows sales, the table gives prices.\"", [
            "While", "Because of", "So"], 0, "\"While\" nối hai ý song song."),
        fb("You still have about ______ minutes for Task 1. (number)", ["20", "twenty"], "Task 1 khoảng 20 phút."),
    ], ["SUB_OVERVIEW", "SUB_DATA_COMPARISON"], ["QT_W1_MIXED"]),

    strategy("RES_STRAT_W2_DISCUSSION_01", "Task 2 thảo luận hai quan điểm", "Task 2 discuss both views", (5, 7),
             "Task 2 Discussion Essays", (
        "Discuss both views and give your opinion", [
            "Đề có ba yêu cầu: quan điểm A, quan điểm B, và ý kiến của bạn. Thiếu ý kiến riêng là trả lời một "
            "phần.",
            "Dàn bài 4 đoạn: mở bài (paraphrase + nêu sẽ bàn cả hai phía và ý kiến của bạn), đoạn quan điểm A, "
            "đoạn quan điểm B (thường là quan điểm bạn đồng ý), kết bài nhắc lại ý kiến.",
            "Trình bày quan điểm của người khác: \"Some people argue that...\", \"Supporters of X claim...\". Nêu "
            "ý kiến của bạn: \"I believe...\", \"In my view...\".",
            "Ý kiến của bạn phải giống nhau ở mở bài và kết bài.",
        ]), [
        mc("How many things must you do in a \"discuss both views and give your opinion\" essay?", ["1", "2", "3"], 2,
           "Quan điểm A, quan điểm B và ý kiến riêng."),
        mc("Where should your opinion first appear?", ["In the introduction", "Only in the conclusion", "Nowhere"], 0,
           "Nêu ý kiến ở mở bài, nhắc lại ở kết bài."),
        mc("Which phrase presents another person's view?", [
            "Some people argue that", "I strongly believe that", "In my view"], 0, "Trình bày quan điểm người khác."),
        mc("Which plan is complete?", [
            "Intro, view A, view B, conclusion with your opinion", "Intro, view A, conclusion", "View B only"], 0,
           "Đủ hai quan điểm và ý kiến riêng."),
        fb("______ my view, both sides have valid points. (one word)", ["In"], "\"In my view\"."),
    ], ["SUB_POSITION", "SUB_PARAGRAPHING"], ["QT_W2_DISCUSSION"]),

    strategy("RES_STRAT_W2_PROBLEM_01", "Task 2 vấn đề và giải pháp", "Task 2 problem and solution", (5, 7),
             "Task 2 Problem-Solution Essays", (
        "Causes or problems, and solutions", [
            "Đề thường hỏi hai câu: nguyên nhân (hoặc vấn đề) và giải pháp. Mỗi câu hỏi một đoạn thân bài.",
            "Giải pháp phải khớp với nguyên nhân đã nêu: nếu nguyên nhân là \"thiếu giao thông công cộng\" thì "
            "giải pháp là \"đầu tư xe buýt, tàu điện\".",
            "Giải pháp nên cụ thể: ai làm (government, schools, individuals), làm gì, và vì sao hiệu quả.",
            "Ngôn ngữ: \"One major cause is...\", \"This stems from...\", \"An effective solution would be to...\", "
            "\"This could be tackled by...\".",
        ]), [
        mc("How many body paragraphs suit a causes-and-solutions essay?", ["One", "Two", "Five"], 1,
           "Một đoạn nguyên nhân, một đoạn giải pháp."),
        mc("Why should solutions match the causes?", [
            "The essay is more coherent and convincing", "It makes the essay shorter", "It is a grammar rule"], 0,
           "Giải pháp khớp nguyên nhân giúp lập luận chặt chẽ."),
        mc("Which solution is the most specific?", [
            "Governments should do something.",
            "City councils could expand bus routes to suburbs so that commuters leave their cars at home.",
            "People should be better."], 1, "Nêu rõ ai làm, làm gì và tác dụng."),
        mc("Which phrase introduces a cause?", ["This stems from", "In conclusion", "For instance"], 0,
           "\"stem from\" = bắt nguồn từ."),
        fb("This problem could be ______ by raising taxes on fuel. (one word: dealt with)", ["tackled", "solved",
                                                                                            "addressed"],
           "\"tackle a problem\"."),
    ], ["SUB_TASK_ADDRESS", "SUB_IDEA_DEV"], ["QT_W2_PROBLEM_SOLUTION"]),

    strategy("RES_STRAT_W2_ADV_DISADV_01", "Task 2 ưu điểm và nhược điểm", "Task 2 advantages and disadvantages",
             (5, 7), "Task 2 Advantages and Disadvantages", (
        "Advantages and disadvantages", [
            "Đọc kỹ câu hỏi: \"What are the advantages and disadvantages?\" chỉ cần nêu cả hai; \"Do the advantages "
            "outweigh the disadvantages?\" cần thêm ý kiến bên nào lớn hơn.",
            "Với dạng \"outweigh\", nêu rõ ở mở bài: \"I believe the benefits outweigh the drawbacks\", và cho "
            "đoạn ủng hộ ý kiến đó nhiều lập luận hơn.",
            "Ngôn ngữ: \"One clear benefit is...\", \"A major drawback is...\", \"On balance,...\".",
            "Tránh liệt kê nhiều ưu điểm ngắn; chọn 1-2 ý mỗi bên và phát triển đầy đủ.",
        ]), [
        mc("\"Do the advantages outweigh the disadvantages?\" requires ______.", [
            "an opinion on which side is stronger", "only a list of advantages", "no opinion"], 0,
           "Dạng outweigh cần nêu bên nào lớn hơn."),
        mc("Which phrase introduces a disadvantage?", ["A major drawback is", "One clear benefit is", "On balance"],
           0, "\"drawback\" = nhược điểm."),
        mc("How many ideas should each side usually have?", ["1-2 well-developed ideas", "6 short ideas", "None"], 0,
           "Ít ý nhưng phát triển đầy đủ."),
        mc("Which phrase introduces your final judgement?", ["On balance,", "For example,", "Firstly,"], 0,
           "\"On balance\" = cân nhắc cả hai bên."),
        fb("I believe the benefits ______ the drawbacks. (one word)", ["outweigh"], "\"outweigh\" = lớn hơn."),
    ], ["SUB_TASK_ADDRESS", "SUB_POSITION"], ["QT_W2_ADV_DISADV"]),

    strategy("RES_STRAT_S_PART1_01", "Speaking Part 1", "Speaking Part 1", (4, 6), "Speaking Part 1", (
        "Part 1: short personal answers", [
            "Part 1 kéo dài 4-5 phút, gồm các câu hỏi về bản thân: quê quán, công việc, học tập, sở thích.",
            "Trả lời 2-3 câu: câu trả lời trực tiếp, lý do hoặc chi tiết, và có thể thêm ví dụ. Không trả lời một "
            "từ, cũng không nói quá dài như Part 2.",
            "Dùng thì đúng theo câu hỏi: \"Do you...?\" trả lời hiện tại đơn; \"Did you... as a child?\" trả lời "
            "quá khứ; \"Will you...?\" trả lời tương lai.",
            "Nói tự nhiên, không học thuộc. Giám khảo nhận ra câu trả lời học thuộc và có thể đổi câu hỏi.",
        ]), [
        mc("How long should a Part 1 answer usually be?", ["One word", "2-3 sentences", "2 minutes"], 1,
           "Part 1: 2-3 câu."),
        mc("\"Did you like reading as a child?\" Which tense should you use?", ["Past simple", "Present simple",
                                                                               "Future"], 0, "Câu hỏi quá khứ."),
        mc("What is the problem with memorised answers?", [
            "They sound unnatural and may not fit the question", "They are too short", "They use slang"], 0,
           "Câu học thuộc nghe gượng và dễ lệch câu hỏi."),
        mc("\"Do you work or study?\" Which answer is best?", [
            "Study.", "I'm a student. I'm in my second year of business at a university in Hanoi.",
            "I will tell you everything about my life for five minutes."], 1, "Ngắn gọn, có chi tiết."),
        fb("Part 1 lasts about 4-______ minutes. (number)", ["5", "five"], "Part 1: 4-5 phút."),
    ], ["SUB_ANSWER_EXTEND"], ["QT_S_PART1"]),

    strategy("RES_STRAT_S_PART3_01", "Speaking Part 3", "Speaking Part 3", (5, 7), "Speaking Part 3", (
        "Part 3: discussing ideas", [
            "Part 3 hỏi các câu trừu tượng, liên quan chủ đề Part 2 nhưng về xã hội nói chung, không phải bản "
            "thân.",
            "Khung trả lời: ý kiến → lý do → ví dụ (có thể về đất nước bạn) → mặt khác hoặc dự đoán. Khoảng 4-6 "
            "câu.",
            "Ngôn ngữ suy đoán và so sánh: \"I'd say...\", \"It depends on...\", \"Compared to the past...\", "
            "\"In the future, it's likely that...\".",
            "Nếu chưa hiểu câu hỏi, có thể nhờ giám khảo nhắc lại: \"Sorry, could you repeat the question?\"",
        ]), [
        mc("Part 3 questions are mostly about ______.", [
            "society and general ideas", "your family details", "your name"], 0, "Part 3: chủ đề xã hội, trừu tượng."),
        mc("Which phrase is useful for speculating?", ["It's likely that...", "My name is...", "Yesterday I..."], 0,
           "Ngôn ngữ suy đoán."),
        mc("Which answer structure fits Part 3?", [
            "Opinion, reason, example, other side", "One word", "A story about your childhood only"], 0,
           "Khung trả lời Part 3."),
        mc("You did not understand the question. What can you say?", [
            "Sorry, could you repeat the question?", "Nothing", "Next question."], 0, "Được phép nhờ nhắc lại."),
        fb("\"It ______ on the situation.\" (one word)", ["depends"], "\"It depends on...\"."),
    ], ["SUB_ANSWER_EXTEND", "SUB_DISCOURSE_MARKER"], ["QT_S_PART3"]),
]

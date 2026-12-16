"""Model answers at band 7-8, written for this project (not official samples). The target band is the author's
estimate and must be checked by a teacher before it is presented as verified. Each model is followed by
questions on why it reaches that band."""
from dsl import fb, mc, res

INSTR = "Read the model answer, then answer the questions about why it scores well."
NOTE = ("Bài mẫu do nhóm biên soạn để luyện tập, không phải bài mẫu chính thức. Band dự kiến cần giáo viên xác "
        "nhận.")


def model(id, name_vi, name_en, title, passage, questions, practices, targets, topics=()):
    return res(id, "model", f"Bài mẫu: {name_vi}", f"Model answer: {name_en}", (6, 8), f"Model Answer - {title}",
               INSTR, questions, passage=passage, practices=practices, targets=targets, topics=list(topics))


RESOURCES = [
    model("RES_MODEL_W2_OPINION_01", "Task 2 quan điểm (Education)", "Task 2 opinion (Education)",
          "Task 2 Opinion (target band 7.5)", (
        "Some people think university education should be free for everyone. To what extent do you agree?", [
            NOTE,
            "In many countries, students graduate with considerable debt, which has led some people to argue that "
            "university should be free for all. While I accept that cost should never prevent talented students "
            "from studying, I believe that completely free tuition is neither fair nor sustainable.",
            "The strongest argument for free education is equality of opportunity. When fees are high, bright "
            "students from low-income families may choose to start work instead of studying, and society loses "
            "their potential. Scotland, for example, abolished tuition fees for its own students partly to widen "
            "access to higher education.",
            "However, making university free for everyone means that taxpayers, including those who never attend "
            "university, pay for degrees that mainly benefit graduates through higher lifetime earnings. Moreover, "
            "when funding is spread across ever larger numbers of students, universities may struggle to maintain "
            "small classes and modern facilities, so the quality of education declines.",
            "A fairer solution, in my view, is a system of means-tested grants combined with loans that are repaid "
            "only once a graduate earns above a certain income. This removes the financial barrier for poorer "
            "students while ensuring that those who benefit most contribute to the cost.",
            "In conclusion, although no one should be excluded from higher education because of money, I disagree "
            "that it should be free for everyone; targeted support is a more just and practical approach.",
        ]), [
        mc("What is the writer's position?", [
            "Fully agree", "Partly agree: support poorer students, but not free for all", "No clear position"], 1,
           "Quan điểm rõ: đồng ý một phần, nêu ngay ở mở bài và nhắc lại ở kết bài."),
        mc("How is the idea in paragraph 2 supported?", [
            "With a specific example (Scotland)", "With a personal story", "It is not supported"], 0,
           "Ví dụ cụ thể giúp ý được phát triển đầy đủ."),
        mc("Which phrase shows less common vocabulary used accurately?", [
            "means-tested grants", "very good things", "a lot of money"], 0, "Collocation học thuật chính xác."),
        mc("Why does this essay reach band 7+ for Coherence and Cohesion?", [
            "Each paragraph has one central idea and ideas progress logically",
            "Every sentence starts with a linking word", "It has one long paragraph"], 0,
           "Mỗi đoạn một ý trung tâm, mạch lập luận rõ."),
        fb("The writer proposes loans that are repaid only once a graduate earns above a certain ______. "
           "(one word)", ["income"], "Đề xuất cụ thể ở đoạn 4."),
    ], ["SUB_POSITION", "SUB_IDEA_DEV"], ["QT_W2_OPINION"], ["TOPIC_EDUCATION"]),

    model("RES_MODEL_W2_DISCUSSION_01", "Task 2 thảo luận hai quan điểm (Technology)",
          "Task 2 discussion (Technology)", "Task 2 Discussion (target band 8)", (
        "Some people believe social media brings people closer together, while others think it makes them more "
        "isolated. Discuss both views and give your own opinion.", [
            NOTE,
            "Social media now connects billions of people, yet its effect on human relationships remains hotly "
            "debated. This essay will examine both sides before arguing that its impact depends largely on how it "
            "is used.",
            "Supporters of social media point out that it allows people to maintain relationships across great "
            "distances. Migrant workers can share daily moments with their children, and old friends who would "
            "otherwise have lost touch can reconnect with a single message. For people with rare illnesses or "
            "minority interests, online communities may provide a sense of belonging that is unavailable locally.",
            "Critics, on the other hand, argue that these connections are often shallow. Scrolling through "
            "carefully edited images of other people's lives can leave users feeling inadequate, and time spent "
            "online frequently replaces face-to-face conversation rather than adding to it. Several studies have "
            "linked heavy use among teenagers to higher levels of loneliness and anxiety.",
            "In my opinion, social media is a tool whose value is determined by its use. When it supplements real "
            "relationships, such as a family video call, it brings people together; when it substitutes for them, "
            "it tends to isolate. Schools could therefore teach young people to use these platforms deliberately "
            "rather than passively.",
            "To sum up, social media can both connect and isolate, and encouraging active rather than passive use "
            "is the key to ensuring that the former outweighs the latter.",
        ]), [
        mc("Where are the two views discussed?", [
            "Paragraphs 2 and 3", "Only in the conclusion", "Mixed in one paragraph"], 0,
           "Mỗi quan điểm một đoạn riêng, đúng yêu cầu \"discuss both views\"."),
        mc("What is the writer's own opinion?", [
            "Social media is always harmful", "Its effect depends on whether it supplements or replaces real "
            "relationships", "Social media is always positive"], 1,
           "Quan điểm cân bằng nhưng rõ ràng, có lý do."),
        mc("Which phrase is an example of a complex structure used accurately?", [
            "a tool whose value is determined by its use", "social media good", "it is very use"], 0,
           "Mệnh đề quan hệ với \"whose\" và bị động."),
        mc("\"the former outweighs the latter\" refers back to ______.", [
            "connecting and isolating", "teenagers and adults", "schools and families"], 0,
           "Tham chiếu chính xác tạo liên kết band 8."),
        fb("Critics argue that online connections are often ______ (= not deep). (one word)", ["shallow"],
           "Từ vựng chính xác: shallow."),
    ], ["SUB_IDEA_DEV", "SUB_PROGRESSION"], ["QT_W2_DISCUSSION"], ["TOPIC_TECHNOLOGY"]),

    model("RES_MODEL_W2_PROBLEM_01", "Task 2 vấn đề và giải pháp (Environment)",
          "Task 2 problem and solution (Environment)", "Task 2 Problem-Solution (target band 7.5)", (
        "Plastic waste is polluting the oceans. What are the causes of this problem, and what can be done to "
        "solve it?", [
            NOTE,
            "Millions of tonnes of plastic enter the oceans every year, harming marine life and, ultimately, human "
            "health. This essay will outline the main causes of this problem and suggest measures that could "
            "reduce it.",
            "The root cause is the sheer volume of single-use plastic produced. Items such as bottles, bags and "
            "food packaging are cheap to make but are used for only minutes before being thrown away. In many "
            "developing countries, waste collection systems have not kept pace with consumption, so rubbish is "
            "dumped in rivers that carry it to the sea.",
            "Tackling this requires action at several levels. Governments could impose taxes on single-use items, "
            "as Ireland did with plastic bags, which cut their use by over ninety per cent within a year. "
            "Manufacturers should also be made responsible for collecting and recycling the packaging they "
            "produce. Finally, wealthier nations could fund waste management infrastructure in the countries "
            "where most ocean plastic originates.",
            "In conclusion, ocean plastic stems mainly from excessive single-use packaging and inadequate waste "
            "systems. A combination of taxation, producer responsibility and international investment offers the "
            "most realistic way to curb it.",
        ]), [
        mc("Which two parts of the question does the essay answer?", [
            "Causes and solutions", "Advantages and disadvantages", "Two opposing views"], 0,
           "Trả lời đủ cả hai phần của đề."),
        mc("How is the solution about taxes supported?", [
            "With the example of Ireland's plastic bag tax", "With an opinion only", "It is not supported"], 0,
           "Ví dụ cụ thể có kết quả đo được."),
        mc("Which collocation is used accurately?", [
            "impose taxes", "make taxes on", "do a tax"], 0, "\"impose taxes on something\"."),
        mc("How are the solutions organised?", [
            "From government, to manufacturers, to international action", "Randomly", "In one sentence"], 0,
           "Sắp xếp theo cấp độ tạo mạch phát triển rõ."),
        fb("The essay says waste systems have not kept ______ with consumption. (one word)", ["pace"],
           "Thành ngữ \"keep pace with\"."),
    ], ["SUB_IDEA_DEV", "SUB_LESS_COMMON_VOCAB"], ["QT_W2_PROBLEM_SOLUTION"], ["TOPIC_ENVIRONMENT"]),

    model("RES_MODEL_W1_LINE_01", "Task 1 biểu đồ đường", "Task 1 line graph", "Task 1 Line Graph (target band 7.5)", (
        "The graph shows the percentage of households with internet access in three countries, 2000-2020.", [
            NOTE,
            "Số liệu của biểu đồ: Country A: 2000 - 20%, 2010 - 55%, 2020 - 90%. Country B: 2000 - 40%, 2010 - "
            "60%, 2020 - 75%. Country C: 2000 - 5%, 2010 - 15%, 2020 - 50%.",
            "The line graph compares the proportion of households with internet access in three countries over a "
            "twenty-year period starting in 2000.",
            "Overall, access rose substantially in all three countries, and Country A, which began in second "
            "place, had overtaken Country B by the end of the period.",
            "In 2000, Country B had the highest rate at 40%, double that of Country A (20%), while only one in "
            "twenty homes in Country C was connected. Over the following decade, Country A grew rapidly to 55%, "
            "almost closing the gap with Country B, which reached 60%.",
            "By 2020, Country A had surged ahead to 90%, whereas growth in Country B slowed, ending at 75%. "
            "Country C saw the most dramatic relative change: although it remained the lowest, its rate increased "
            "tenfold to reach half of all households.",
        ]), [
        mc("What makes the overview strong?", [
            "It states the general trend and the key change in ranking without detailed figures",
            "It lists every figure", "It gives the writer's opinion"], 0,
           "Overview nêu xu hướng chung và sự thay đổi thứ hạng."),
        mc("\"double that of Country A\" is an example of ______.", [
            "accurate comparison", "an overview", "an opinion"], 0, "So sánh số liệu chính xác: 40 = 2 × 20."),
        mc("Country C rose from 5% to 50%. The model describes this as ______.", [
            "a tenfold increase", "a double increase", "a slight rise"], 0, "50 = 10 × 5."),
        mc("How are the body paragraphs organised?", [
            "By time: 2000-2010, then 2020", "By the writer's preference", "Alphabetically"], 0,
           "Chia đoạn theo mốc thời gian, nhóm ý hợp lý."),
        fb("\"one in twenty\" homes means ______ per cent. (number)", ["5", "five"], "1/20 = 5%."),
    ], ["SUB_OVERVIEW", "SUB_DATA_COMPARISON"], ["QT_W1_LINE"]),

    model("RES_MODEL_W1_PROCESS_01", "Task 1 quy trình", "Task 1 process", "Task 1 Process (target band 7)", (
        "The diagram shows how recycled paper is produced.", [
            NOTE,
            "Các bước trong sơ đồ: thu gom giấy cũ → phân loại → ngâm nước và nghiền thành bột → lọc bỏ mực → "
            "ép và sấy khô → cuộn thành giấy mới → chuyển đến nhà máy in.",
            "The diagram illustrates the stages involved in turning used paper into new paper rolls.",
            "Overall, the process consists of seven stages, beginning with the collection of waste paper and "
            "ending with the delivery of new rolls to printing companies.",
            "First, used paper is collected from homes and offices and taken to a recycling centre, where it is "
            "sorted by type. It is then soaked in water and broken down into a pulp. At the next stage, the ink is "
            "removed by filtering the pulp.",
            "Once the pulp is clean, it is pressed into thin sheets, which are dried using heated rollers. Finally, "
            "the dry paper is wound onto large rolls, which are transported to printing companies to be used "
            "again.",
        ]), [
        mc("Which verb form is used most in the description?", [
            "Present simple passive (is collected, is sorted)", "Past simple active", "Future"], 0,
           "Quy trình dùng hiện tại đơn bị động."),
        mc("What does the overview include?", [
            "The number of stages and the start and end points", "Every stage in detail", "An opinion"], 0,
           "Overview quy trình: số bước, điểm đầu, điểm cuối."),
        mc("Which words show sequence?", ["First, then, at the next stage, once, finally", "However, moreover",
                                          "Because, so"], 0, "Từ chỉ trình tự giúp mạch lạc."),
        mc("\"Once the pulp is clean, it is pressed...\" shows ______.", [
            "a time clause joining two stages", "a list", "a comparison"], 0,
           "Mệnh đề thời gian nối hai bước, tăng độ đa dạng ngữ pháp."),
        fb("The paper is soaked in water and broken ______ into a pulp. (one word)", ["down"],
           "Cụm động từ \"break down\"."),
    ], ["SUB_OVERVIEW", "SUB_KEY_FEATURES"], ["QT_W1_PROCESS"]),

    model("RES_MODEL_S_PART2_01", "Speaking Part 2 (Travel)", "Speaking Part 2 (Travel)",
          "Speaking Part 2 (target band 7.5)", (
        "Describe a place you visited that you would like to go back to.", [
            NOTE,
            "I'd like to talk about Hoi An, an old trading town in central Vietnam, which I visited with my "
            "university friends a couple of years ago.",
            "We went there during the summer break, mainly because we'd heard so much about the lantern festival. "
            "We stayed for three days in a small guesthouse just a stone's throw from the river.",
            "What struck me most was the atmosphere in the evening. Once the sun goes down, the whole old quarter "
            "is lit up by hundreds of silk lanterns, and people float paper candles on the river. It's incredibly "
            "peaceful, despite the crowds. During the day, we cycled out to the rice fields and a nearby beach, "
            "which was a nice contrast to the busy streets.",
            "The reason I'd love to go back is that we rushed everything. We only had time for a quick tailor "
            "shop visit and a cooking class, and I'd like to take things at a slower pace next time, maybe stay a "
            "week, and explore the craft villages around the town. To be honest, I think it's one of those places "
            "that you appreciate more the second time round.",
        ]), [
        mc("How does the answer cover the task?", [
            "It says what, when, why, and why the speaker wants to return", "It only describes the weather",
            "It gives a list of places"], 0, "Trả lời đủ các gợi ý của đề."),
        mc("Which phrase is a natural idiom?", ["a stone's throw from", "a rock far away", "very near near"], 0,
           "\"a stone's throw from\" = rất gần."),
        mc("\"What struck me most was...\" is an example of ______.", [
            "a cleft structure for emphasis", "a question", "a passive"], 0, "Cấu trúc nhấn mạnh."),
        mc("Why does this answer score well on Fluency and Coherence?", [
            "It is organised and extended with reasons and details", "It is very short", "It uses only simple words"],
           0, "Câu trả lời có tổ chức, mở rộng bằng lý do và chi tiết."),
        fb("I'd like to take things at a slower ______ next time. (one word)", ["pace"], "\"at a slower pace\"."),
    ], ["SUB_ANSWER_EXTEND", "SUB_LESS_COMMON_VOCAB"], ["QT_S_PART2"], ["TOPIC_TRAVEL"]),

    model("RES_MODEL_S_PART3_01", "Speaking Part 3 (Work)", "Speaking Part 3 (Work)",
          "Speaking Part 3 (target band 8)", (
        "Do you think people will work from home more in the future?", [
            NOTE,
            "I think so, yes, at least for office jobs. The pandemic proved that a lot of work can be done "
            "remotely, and once companies had invested in the technology, many of them realised they could save "
            "a fortune on office space.",
            "That said, I don't think the office will disappear altogether. Some things, like training new staff "
            "or brainstorming, just work better face to face, and a lot of people actually miss the social side "
            "of work. So what we'll probably see is a hybrid model, where people come in two or three days a week.",
            "The bigger question, I suppose, is what happens to jobs that can't be done from home, like nursing or "
            "construction. If remote work becomes a perk mainly for well-paid professionals, it could widen the "
            "gap between different kinds of workers, which is something governments may need to think about.",
        ]), [
        mc("How does the speaker develop the answer?", [
            "Direct answer, reason, contrast, then a wider implication", "Only yes", "A memorised story"], 0,
           "Câu trả lời Part 3 band 8: trả lời, lý do, mặt trái, mở rộng."),
        mc("\"That said\" introduces ______.", ["a contrasting point", "an example", "a conclusion"], 0,
           "\"That said\" = tuy vậy."),
        mc("Which phrase is natural, idiomatic vocabulary?", ["save a fortune", "save many money", "keep money big"],
           0, "\"save a fortune\" = tiết kiệm rất nhiều tiền."),
        mc("\"If remote work becomes a perk..., it could widen the gap\" shows ______.", [
            "a conditional used to speculate", "a past tense story", "a question"], 0,
           "Câu điều kiện để suy đoán, đúng chức năng Part 3."),
        fb("What we'll probably see is a ______ model. (one word: a mix of home and office)", ["hybrid"],
           "\"hybrid\" = kết hợp."),
    ], ["SUB_ANSWER_EXTEND", "SUB_GRAMMAR_RANGE"], ["QT_S_PART3"], ["TOPIC_WORK"]),
]

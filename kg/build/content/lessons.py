"""Lessons: one per SubSkill. A short explanation (Vietnamese, English examples) and a few check questions.
A lesson TEACHES its SubSkill and FIXES the remediable errors of that SubSkill."""
from dsl import fb, mc, res

INSTR = "Read the explanation, then answer the questions."


def lesson(sub, name_vi, name_en, bands, title, passage, questions, fixes=()):
    return res(f"RES_LESSON_{sub}_01", "lesson", f"Bài giải thích: {name_vi}", f"Lesson: {name_en}", bands,
               f"Lesson - {title}", INSTR, questions, passage=passage, teaches=[f"SUB_{sub}"], fixes=list(fixes))


RESOURCES = [
    # ----------------------------------------------------------------------------------- Writing Task 1 (TA)
    lesson("OVERVIEW", "Viết câu tổng quan Task 1", "Writing a Task 1 overview", (5, 7), "Task 1 Overview", (
        "Câu tổng quan (overview) trong Writing Task 1", [
            "Overview là 1-2 câu nêu bức tranh chung của biểu đồ: xu hướng lớn nhất, hạng mục cao nhất hoặc thấp "
            "nhất, hay sự khác biệt nổi bật. Thiếu overview thì Task Achievement khó vượt band 5.",
            "Overview không có số liệu chi tiết. Ví dụ đúng: \"Overall, online courses became more popular while "
            "classroom courses declined.\" Ví dụ sai: \"Overall, online courses rose from 2,000 to 20,000.\"",
            "Cách tìm ý: so sánh điểm đầu và điểm cuối, tìm hạng mục lớn nhất, và xem có xu hướng nào ngược "
            "chiều không. Với quy trình (process) thì nêu số bước và điểm bắt đầu, kết thúc.",
            "Vị trí: ngay sau câu mở bài hoặc ở cuối bài, mở đầu bằng \"Overall,\" hoặc \"In general,\".",
        ]), [
        mc("Which sentence is the best overview?", [
            "Overall, car use rose steadily while bus travel fell over the period.",
            "Overall, car use was 45% in 2000 and 60% in 2020.",
            "In 2000, 45% of people travelled by car."], 0,
           "Overview nêu xu hướng chung, không nêu số liệu chi tiết."),
        mc("What should a process diagram overview mention?", [
            "The exact time of each step",
            "How many stages there are and the start and end of the process",
            "Your opinion about the process"], 1,
           "Với quy trình, overview nêu số giai đoạn và điểm đầu, điểm cuối."),
        mc("Which detail does NOT belong in an overview?", [
            "The biggest category",
            "The main trend",
            "The figure for every year"], 2,
           "Số liệu từng năm thuộc phần thân bài, không thuộc overview."),
        fb("______, the number of tourists increased significantly over the period. (one word)",
           ["Overall"], "\"Overall\" là cách mở đầu overview phổ biến nhất."),
    ], fixes=["ERR_NO_OVERVIEW"]),

    lesson("KEY_FEATURES", "Chọn đặc điểm chính Task 1", "Selecting key features in Task 1", (5, 7),
           "Task 1 Key Features", (
        "Chọn và nhóm đặc điểm chính", [
            "Task 1 không yêu cầu nêu mọi số liệu. Giám khảo đánh giá khả năng chọn đặc điểm quan trọng: giá trị "
            "cao nhất, thấp nhất, thay đổi lớn nhất, điểm giao nhau và các ngoại lệ.",
            "Hãy nhóm các hạng mục có xu hướng giống nhau vào cùng một đoạn. Ví dụ: một đoạn cho các hạng mục "
            "tăng, một đoạn cho các hạng mục giảm.",
            "Mỗi đặc điểm chính cần có số liệu minh họa: \"Spending on rent rose sharply, from 30% to 45%.\"",
            "Liệt kê máy móc từng năm, từng cột (\"In 2000... In 2001... In 2002...\") là dấu hiệu của band 5.",
        ]), [
        mc("Which is a key feature of a line graph?", [
            "The colour of each line",
            "The point where two lines cross",
            "The title of the chart"], 1,
           "Điểm giao nhau là thay đổi quan trọng nên là đặc điểm chính."),
        mc("How should you organise the body paragraphs?", [
            "One paragraph for every year",
            "Group categories with similar trends together",
            "Write all numbers in one long paragraph"], 1,
           "Nhóm các hạng mục có xu hướng giống nhau giúp bài mạch lạc và làm nổi bật đặc điểm chính."),
        mc("A learner writes: \"In 2000 it was 5. In 2001 it was 6. In 2002 it was 7.\" What is the problem?", [
            "Details are listed mechanically",
            "The numbers are wrong",
            "There is no conclusion"], 0,
           "Liệt kê máy móc thay vì nêu xu hướng (\"rose steadily from 5 to 7\")."),
        fb("Each key feature should be supported with ______ from the chart. (one word)",
           ["data", "figures", "numbers"], "Đặc điểm chính cần số liệu minh họa."),
    ], fixes=["ERR_MISSING_KEY_FEATURE"]),

    lesson("DATA_COMPARISON", "So sánh số liệu chính xác", "Comparing data accurately", (6, 8),
           "Comparing Data", (
        "Ngôn ngữ so sánh số liệu", [
            "So sánh hơn và nhất: \"higher than\", \"the highest\", \"twice as much as\", \"three times as many "
            "as\". Dùng \"many\" với danh từ đếm được và \"much\" với danh từ không đếm được.",
            "Tỷ lệ: \"a quarter (25%)\", \"just over half (52%)\", \"nearly a third (32%)\". Kiểm tra lại phép tính "
            "trước khi viết: 40 so với 20 là \"double\", không phải \"triple\".",
            "Mức độ thay đổi: \"rose sharply / slightly\", \"a dramatic fall\", \"remained stable\", "
            "\"fluctuated\". Chọn từ khớp với độ lớn thực tế của thay đổi.",
            "Band 8 yêu cầu so sánh chính xác và chọn lọc, không chỉ mô tả từng số riêng lẻ.",
        ]), [
        mc("Sales were 20 in May and 60 in June. Sales in June were ______ those in May.", [
            "twice as high as", "three times as high as", "a quarter of"], 1, "60 = 3 × 20."),
        mc("48% of students walked to school. This is ______.", [
            "just under half", "just over half", "about a third"], 0, "48% gần 50% và nhỏ hơn 50%."),
        mc("The figure went from 50 to 51. Which verb fits best?", [
            "soared", "rose slightly", "plummeted"], 1, "Tăng 1 đơn vị là thay đổi nhỏ."),
        fb("Women spent twice as ______ money on clothes as men. (one word)", ["much"],
           "\"money\" không đếm được nên dùng \"much\"."),
    ], fixes=["ERR_DATA_INACCURATE"]),

    # ----------------------------------------------------------------------------------- Writing Task 2 (TR)
    lesson("TASK_ADDRESS", "Trả lời đủ các phần của đề", "Answering every part of the question", (4, 6),
           "Answering the Whole Question", (
        "Phân tích đề trước khi viết", [
            "Nhiều đề Task 2 có hai câu hỏi, ví dụ \"Why is this happening? Is it a positive or negative "
            "development?\". Trả lời thiếu một câu là lỗi trả lời một phần, Task Response khó vượt band 5.",
            "Cách làm: gạch chân chủ đề, giới hạn của chủ đề (ví dụ \"in cities\", \"young people\") và từng câu "
            "hỏi. Mỗi câu hỏi cần ít nhất một đoạn thân bài.",
            "Đề \"Discuss both views and give your opinion\" có ba yêu cầu: quan điểm thứ nhất, quan điểm thứ hai "
            "và ý kiến của bạn.",
            "Viết đúng phạm vi: đề hỏi về \"children\" thì không viết về \"adults\" nói chung.",
        ]), [
        mc("\"Why do people move to cities? Is this positive or negative?\" How many questions must you answer?", [
            "One", "Two", "Three"], 1, "Đề có hai câu hỏi: nguyên nhân và đánh giá tích cực hay tiêu cực."),
        mc("\"Discuss both views and give your own opinion.\" Which plan is complete?", [
            "View A only, then conclusion",
            "View A, view B, and your opinion",
            "Your opinion only"], 1, "Đề yêu cầu cả hai quan điểm và ý kiến riêng."),
        mc("The question is about \"children in cities\". Which body paragraph is off focus?", [
            "Why city children spend more time indoors",
            "How adults in the countryside find jobs",
            "How parks help city children"], 1, "Đoạn về người lớn ở nông thôn nằm ngoài phạm vi đề."),
        fb("Before writing, ______ every question in the task so that none is missed. (one word)",
           ["underline", "highlight"], "Gạch chân từng câu hỏi để không bỏ sót."),
    ], fixes=["ERR_PARTIAL_ANSWER"]),

    lesson("POSITION", "Nêu quan điểm rõ ràng", "Stating a clear position", (5, 7), "Stating Your Position", (
        "Quan điểm rõ và nhất quán", [
            "Với đề hỏi ý kiến (\"To what extent do you agree?\"), câu luận điểm (thesis) ở mở bài phải nói rõ "
            "bạn đồng ý, không đồng ý hay đồng ý một phần.",
            "Ví dụ rõ: \"I completely agree that university education should be free.\" Ví dụ mơ hồ: \"There "
            "are many opinions about this topic.\"",
            "Quan điểm phải giống nhau ở mở bài, thân bài và kết bài. Đổi quan điểm giữa bài là lỗi quan điểm "
            "không nhất quán.",
            "Đồng ý một phần vẫn được, miễn là nói rõ phần nào đồng ý, phần nào không.",
        ]), [
        mc("Which thesis states a clear position?", [
            "This is a controversial issue nowadays.",
            "I strongly disagree that zoos should be closed.",
            "There are both advantages and disadvantages."], 1, "Câu B nói rõ \"strongly disagree\"."),
        mc("The introduction agrees, but the conclusion disagrees. What is the problem?", [
            "The position is inconsistent", "The essay is too long", "There are no examples"], 0,
           "Quan điểm phải nhất quán từ đầu đến cuối."),
        mc("Which sentence shows partial agreement clearly?", [
            "I agree to some extent: fees should be lower, but not removed completely.",
            "Some people agree and some people disagree.",
            "It depends."], 0, "Câu A nói rõ phần đồng ý và phần không đồng ý."),
        fb("Your opinion should be stated in the ______ and repeated in the conclusion. (one word)",
           ["introduction"], "Nêu quan điểm ở mở bài, nhắc lại ở kết bài."),
    ], fixes=["ERR_UNCLEAR_POSITION"]),

    lesson("IDEA_DEV", "Phát triển ý và dẫn chứng", "Developing and supporting ideas", (5, 7), "Developing Ideas", (
        "Mở rộng một ý chính", [
            "Một đoạn thân bài tốt có cấu trúc: câu chủ đề (ý chính), giải thích (vì sao, như thế nào), ví dụ cụ "
            "thể, và câu chốt nối với đề.",
            "Ví dụ: \"Free public transport reduces traffic. When buses cost nothing, many commuters leave their "
            "cars at home. In Tallinn, for instance, car journeys fell after fares were removed.\"",
            "Khái quát quá mức (\"Everyone hates exams\", \"Technology always makes people lonely\") làm ý yếu đi. "
            "Hãy dùng từ giới hạn: \"many\", \"often\", \"in some cases\".",
            "Ít ý nhưng phát triển sâu tốt hơn nhiều ý chỉ liệt kê. Band 7 cần ý chính được mở rộng và có dẫn "
            "chứng.",
        ]), [
        mc("What usually comes after the topic sentence?", [
            "A new unrelated idea", "An explanation of the idea", "The conclusion of the essay"], 1,
           "Sau câu chủ đề là phần giải thích ý."),
        mc("Which sentence over-generalises?", [
            "Many teenagers spend too much time online.",
            "All teenagers are addicted to their phones.",
            "Some teenagers use phones for learning."], 1, "\"All\" là khái quát quá mức, không thể chứng minh."),
        mc("Which is the best supporting example?", [
            "This is very important for everyone.",
            "In Japan, school lunches are planned by nutritionists, which improves children's diets.",
            "There are many examples of this."], 1, "Ví dụ B cụ thể và liên quan trực tiếp đến ý."),
        fb("Use hedging words such as \"many\" or \"______\" to avoid over-generalising. (one word)",
           ["often", "some", "usually", "most"], "Từ giới hạn giúp nhận định chính xác hơn."),
    ], fixes=["ERR_UNDERDEVELOPED", "ERR_OVERGENERALISE"]),

    # ----------------------------------------------------------------------------------- Coherence & Cohesion
    lesson("LINKING", "Dùng từ nối đúng và vừa đủ", "Using linking words correctly", (4, 6), "Linking Words", (
        "Từ nối: đúng nghĩa, không lạm dụng", [
            "Mỗi từ nối có một chức năng: thêm ý (moreover, in addition), đối lập (however, on the other hand), "
            "nguyên nhân - kết quả (therefore, as a result), ví dụ (for example).",
            "Dùng sai nghĩa làm người đọc hiểu sai quan hệ giữa hai câu. Ví dụ sai: \"It was raining. Therefore, "
            "we went to the beach.\"",
            "Lạm dụng: đặt từ nối ở đầu mọi câu (\"Firstly... Secondly... Moreover... Furthermore...\") làm bài "
            "máy móc. Nhiều câu tự liên kết bằng nội dung mà không cần từ nối.",
            "\"However\" đứng đầu câu có dấu phẩy sau; \"but\" nối hai mệnh đề trong cùng một câu.",
        ]), [
        mc("Cars are convenient. ______, they cause pollution.", ["However", "Therefore", "For example"], 0,
           "Hai ý đối lập nên dùng \"However\"."),
        mc("Prices rose sharply. ______, many families bought less food.", [
            "On the other hand", "As a result", "In contrast"], 1, "Câu sau là kết quả của câu trước."),
        mc("What is wrong with starting every sentence with a linking word?", [
            "It is grammatically wrong", "It sounds mechanical", "It makes the essay too short"], 1,
           "Lạm dụng từ nối làm bài máy móc, ảnh hưởng điểm Coherence & Cohesion."),
        fb("Many students work part-time. For ______, my brother works in a café. (one word)", ["example", "instance"],
           "\"For example\" hoặc \"For instance\" để đưa ví dụ."),
    ], fixes=["ERR_LINKER_MISUSE", "ERR_LINKER_OVERUSE"]),

    lesson("PARAGRAPHING", "Chia đoạn hợp lý", "Paragraphing", (4, 6), "Paragraphing", (
        "Mỗi đoạn một ý trung tâm", [
            "Bài Task 2 thường có 4-5 đoạn: mở bài, 2-3 đoạn thân bài, kết bài. Task 1 thường có 3-4 đoạn.",
            "Mỗi đoạn thân bài nói về một ý trung tâm, nêu ở câu đầu đoạn (câu chủ đề). Ý mới thì sang đoạn mới.",
            "Không viết cả bài thành một khối, và cũng không viết mỗi câu thành một đoạn.",
            "Để trống một dòng giữa các đoạn để giám khảo thấy rõ bố cục.",
        ]), [
        mc("How many paragraphs does a typical Task 2 essay have?", ["One", "Two", "Four or five"], 2,
           "Mở bài, 2-3 đoạn thân bài và kết bài."),
        mc("When should you start a new paragraph?", [
            "After every sentence", "When you move to a new main idea", "Only when the page ends"], 1,
           "Ý mới thì sang đoạn mới."),
        mc("Where is the topic sentence usually placed?", [
            "At the start of the paragraph", "In the middle", "In the conclusion only"], 0,
           "Câu chủ đề thường ở đầu đoạn."),
        fb("Each body paragraph should have one ______ idea. (one word)", ["main", "central"],
           "Mỗi đoạn thân bài có một ý trung tâm."),
    ], fixes=["ERR_NO_PARAGRAPH"]),

    lesson("REFERENCING", "Tham chiếu và thay thế", "Referencing and substitution", (6, 7), "Referencing", (
        "Dùng đại từ và từ thay thế", [
            "Tham chiếu (this, these, it, they, such) giúp tránh lặp lại danh từ và nối câu với nhau: \"Many "
            "cities ban cars from the centre. This policy reduces pollution.\"",
            "Tham chiếu phải rõ ràng: người đọc cần biết \"it\" hay \"this\" chỉ cái gì. Nếu câu trước có hai "
            "danh từ, hãy dùng \"this + danh từ\" (\"this problem\", \"these measures\").",
            "Thay thế: \"one / ones\" thay cho danh từ đếm được (\"old buildings and new ones\"), \"do so\" thay "
            "cho cụm động từ.",
            "Lỗi thường gặp: dùng \"it\" cho danh từ số nhiều, hoặc \"this\" đứng một mình khi ý trước không rõ.",
        ]), [
        mc("Governments should invest in trains. ______ would reduce traffic.", [
            "This investment", "They", "It's"], 0, "\"This investment\" chỉ rõ đối tượng được tham chiếu."),
        mc("Smartphones are useful, but ______ can be distracting.", ["it", "they", "this"], 1,
           "\"Smartphones\" số nhiều nên dùng \"they\"."),
        mc("I prefer modern flats to old ______.", ["one", "ones", "it"], 1,
           "\"ones\" thay cho danh từ số nhiều \"flats\"."),
        fb("Some people recycle, but others refuse to do ______. (one word)", ["so"],
           "\"do so\" thay cho cụm \"recycle\"."),
    ], fixes=["ERR_UNCLEAR_REFERENCE"]),

    lesson("PROGRESSION", "Phát triển ý mạch lạc", "Clear progression of ideas", (7, 8), "Progression of Ideas", (
        "Mạch phát triển xuyên suốt bài (band 7-8)", [
            "Band 7 yêu cầu \"clear progression throughout\": mỗi đoạn nối tiếp đoạn trước một cách logic, người "
            "đọc thấy được lập luận đi đến đâu.",
            "Sắp xếp ý theo trật tự có lý do: từ quan trọng ít đến quan trọng nhiều, từ nguyên nhân đến hệ quả, "
            "hoặc từ cá nhân đến xã hội.",
            "Câu chủ đề mỗi đoạn nên nhắc lại luận điểm chung và báo hiệu ý mới: \"A more serious consequence, "
            "however, is...\"",
            "Câu cuối đoạn có thể chuẩn bị cho đoạn sau. Liên kết bằng ý tốt hơn chỉ dùng từ nối.",
        ]), [
        mc("Which topic sentence best shows progression to a stronger point?", [
            "Another thing is pollution.",
            "A more serious consequence, however, is the damage to public health.",
            "Pollution is bad."], 1, "Câu B nối với đoạn trước và báo hiệu ý quan trọng hơn."),
        mc("Which order of ideas is most logical for a cause-effect essay?", [
            "Effects, then causes, then causes again",
            "Causes first, then their effects",
            "Random order"], 1, "Nguyên nhân trước, hệ quả sau là trình tự hợp lý."),
        mc("What does \"clear progression throughout\" mean?", [
            "Each paragraph is longer than the last",
            "The argument develops logically from start to finish",
            "Every sentence uses a linking word"], 1, "Lập luận phát triển logic từ đầu đến cuối."),
        fb("Ideas can be ordered from the least to the most ______. (one word)", ["important", "serious"],
           "Sắp xếp theo mức độ quan trọng tăng dần."),
    ]),

    # ----------------------------------------------------------------------------------- Lexical Resource
    lesson("WORD_CHOICE", "Chọn từ đúng nghĩa và ngữ cảnh", "Choosing the right word", (5, 6), "Word Choice", (
        "Chọn từ đúng nghĩa", [
            "Nhiều từ tiếng Anh có nghĩa gần nhau nhưng dùng khác nhau: \"economic\" (thuộc kinh tế) và "
            "\"economical\" (tiết kiệm); \"affect\" (động từ) và \"effect\" (danh từ).",
            "Dịch từng từ từ tiếng Việt dễ sai: \"học kiến thức\" là \"gain knowledge\", không phải \"learn "
            "knowledge\"; \"tăng ý thức\" là \"raise awareness\".",
            "Khi không chắc, chọn từ đơn giản mà đúng thay vì từ khó mà sai. Lỗi chọn từ làm giảm điểm nhiều hơn "
            "việc dùng từ phổ biến.",
            "Học từ theo cụm và theo câu ví dụ, không học từ riêng lẻ.",
        ]), [
        mc("A small car is more ______ to run.", ["economic", "economical", "economy"], 1,
           "\"economical\" nghĩa là tiết kiệm."),
        mc("Air pollution can ______ people's health.", ["affect", "effect", "infect"], 0,
           "\"affect\" là động từ: ảnh hưởng đến."),
        mc("Students go to university to ______ knowledge.", ["learn", "gain", "study"], 1,
           "Cụm đúng là \"gain knowledge\"."),
        fb("The campaign aims to ______ awareness of climate change. (one word)", ["raise"],
           "Cụm cố định: \"raise awareness\"."),
    ], fixes=["ERR_WORD_CHOICE"]),

    lesson("COLLOCATION", "Kết hợp từ tự nhiên", "Natural collocations", (6, 7), "Collocations", (
        "Collocation: từ hay đi cùng nhau", [
            "Collocation là các từ người bản ngữ hay dùng cùng nhau: \"make a decision\" (không phải \"do a "
            "decision\"), \"heavy traffic\" (không phải \"big traffic\").",
            "Các nhóm hay gặp: động từ + danh từ (take a risk, pay attention), tính từ + danh từ (a strong "
            "argument, a major problem), trạng từ + tính từ (highly effective).",
            "Band 7 Lexical Resource yêu cầu có ý thức về collocation. Collocation sai làm câu nghe không tự "
            "nhiên dù ngữ pháp đúng.",
            "Mẹo: tra từ điển collocation, ghi cả cụm vào sổ, và đọc bài mẫu để thấy collocation trong ngữ cảnh.",
        ]), [
        mc("The government must ______ a decision soon.", ["do", "make", "take part"], 1, "\"make a decision\"."),
        mc("There is always ______ traffic in the city centre.", ["heavy", "big", "strong"], 0, "\"heavy traffic\"."),
        mc("This method is ______ effective.", ["highly", "tall", "deeply"], 0, "\"highly effective\"."),
        fb("Students should pay ______ in class. (one word)", ["attention"], "\"pay attention\"."),
    ], fixes=["ERR_COLLOCATION"]),

    lesson("PARAPHRASE", "Diễn đạt lại và tránh lặp từ", "Paraphrasing and avoiding repetition", (5, 7),
           "Paraphrasing", (
        "Diễn đạt lại", [
            "Lặp một từ quá nhiều lần (ví dụ \"environment\" 10 lần) làm giảm điểm Lexical Resource.",
            "Ba cách diễn đạt lại: dùng từ đồng nghĩa (children → young people), đổi dạng từ (pollute → "
            "pollution), và đổi cấu trúc câu (\"Many people use cars\" → \"Cars are used by many people\").",
            "Từ đồng nghĩa phải đúng ngữ cảnh: \"elderly people\" và \"old people\" thay được nhau, nhưng \"aged "
            "wine\" thì không nói \"elderly wine\".",
            "Mở bài nên diễn đạt lại đề, không chép nguyên câu đề.",
        ]), [
        mc("Which is the best paraphrase of \"children\"?", ["young people", "babies only", "adults"], 0,
           "\"young people\" có nghĩa gần nhất."),
        mc("\"Many people use public transport.\" Which paraphrase keeps the meaning?", [
            "Public transport is used by a large number of people.",
            "Nobody likes public transport.",
            "Public transport is expensive."], 0, "Đổi sang câu bị động và dùng \"a large number of\"."),
        mc("Why should you not copy the question in the introduction?", [
            "Copied words are not counted and show limited vocabulary",
            "It makes the essay too short",
            "It is not allowed to mention the topic"], 0, "Chép nguyên đề không thể hiện vốn từ."),
        fb("The noun form of \"pollute\" is ______. (one word)", ["pollution"], "Đổi dạng từ: pollute → pollution."),
    ], fixes=["ERR_REPETITION"]),

    lesson("SPELLING_WORDFORM", "Chính tả và dạng từ", "Spelling and word forms", (4, 6), "Word Forms", (
        "Chọn đúng dạng từ", [
            "Mỗi vị trí trong câu cần một loại từ: sau mạo từ là danh từ (the development), trước danh từ là tính "
            "từ (an economic problem), bổ nghĩa cho động từ là trạng từ (grow rapidly).",
            "Hậu tố giúp nhận ra loại từ: -tion, -ment, -ness (danh từ); -ful, -ive, -al (tính từ); -ly (trạng "
            "từ); -ise/-ize, -en (động từ).",
            "Các từ hay viết sai: environment, government, necessary, accommodation, business, beginning.",
            "Dành 2-3 phút cuối để soát chính tả và dạng từ.",
        ]), [
        mc("The ______ of the city has been very fast.", ["develop", "development", "developed"], 1,
           "Sau \"The\" cần danh từ."),
        mc("The population grew ______ in the 1990s.", ["rapid", "rapidly", "rapidity"], 1,
           "Bổ nghĩa cho động từ \"grew\" cần trạng từ."),
        mc("Which word is spelled correctly?", ["goverment", "government", "governmant"], 1, "government."),
        fb("Exercise is ______ for your health. (form of \"benefit\")", ["beneficial"],
           "Sau \"is\" cần tính từ: beneficial."),
    ], fixes=["ERR_WORD_FORM"]),

    lesson("LESS_COMMON_VOCAB", "Dùng từ ít phổ biến", "Using less common vocabulary", (7, 8),
           "Less Common Vocabulary", (
        "Từ ít phổ biến (band 7-8)", [
            "Band 7 cần \"less common lexical items\": từ chính xác hơn từ thông dụng. Ví dụ: \"a big problem\" → "
            "\"a pressing issue\"; \"very important\" → \"crucial\"; \"get worse\" → \"deteriorate\".",
            "Từ ít phổ biến phải đúng nghĩa và đúng collocation. Dùng sai từ khó còn bị trừ điểm nặng hơn dùng "
            "đúng từ dễ.",
            "Nguồn tốt: danh sách Academic Word List, bài mẫu band 8, báo như BBC hay The Guardian.",
            "Không nhồi từ khó vào mọi câu. Dùng ở chỗ cần độ chính xác, giữ câu tự nhiên.",
        ]), [
        mc("Which phrase is a more precise version of \"a big problem\"?", [
            "a pressing issue", "a large trouble", "a huge thing"], 0, "\"a pressing issue\" là collocation tự nhiên."),
        mc("Air quality in the city has ______ (become worse).", ["deteriorated", "deteriorate", "detoured"], 0,
           "\"deteriorated\": trở nên tồi tệ hơn."),
        mc("Which sentence uses a less common word correctly?", [
            "Education plays a pivotal role in reducing poverty.",
            "Education plays a pivotal in reducing poverty.",
            "Education pivots a role in poverty."], 0, "\"play a pivotal role\" là cụm đúng."),
        fb("Regular exercise is ______ (= extremely important) for mental health. (one word)",
           ["crucial", "vital", "essential"], "Từ chính xác hơn \"very important\"."),
    ]),

    lesson("REGISTER", "Văn phong học thuật", "Academic register", (6, 7), "Academic Style", (
        "Văn phong trang trọng cho Writing", [
            "Writing Task 1 và Task 2 dùng văn phong học thuật. Tránh từ lóng và từ quá thân mật: \"kids\" → "
            "\"children\", \"a lot of\" → \"a large number of\", \"get\" → \"obtain / receive\".",
            "Tránh viết tắt: \"don't\" → \"do not\", \"can't\" → \"cannot\".",
            "Hạn chế \"you\" chỉ người nói chung; dùng \"people\", \"individuals\" hoặc câu bị động.",
            "Speaking thì ngược lại: văn phong tự nhiên, thân mật vừa phải là phù hợp. Biết đổi văn phong theo "
            "tình huống là dấu hiệu của band 7.",
        ]), [
        mc("Which word is best for an academic essay?", ["kids", "children", "little ones"], 1,
           "\"children\" là từ trung tính, trang trọng."),
        mc("Which sentence is in academic style?", [
            "Lots of folks can't afford houses.",
            "Many people cannot afford to buy a house.",
            "Loads of people can't buy houses."], 1, "Câu B không viết tắt và không dùng từ thân mật."),
        mc("Replace \"you\": \"If you exercise, you live longer.\"", [
            "People who exercise tend to live longer.",
            "If u exercise u live longer.",
            "You guys should exercise."], 0, "Dùng \"people\" thay cho \"you\"."),
        fb("In formal writing, write \"do not\" instead of \"______\". (one word)", ["don't", "dont"],
           "Không viết tắt trong bài học thuật."),
    ], fixes=["ERR_INFORMAL_STYLE"]),

    # ----------------------------------------------------------------------------------- Grammar
    lesson("ARTICLE", "Mạo từ a / an / the", "Articles a / an / the", (4, 6), "Articles", (
        "Mạo từ", [
            "\"a / an\" dùng với danh từ đếm được số ít, nhắc đến lần đầu hoặc không xác định. \"an\" đứng trước "
            "âm nguyên âm: an hour, an increase, a university.",
            "\"the\" dùng khi người đọc biết đang nói về cái nào: đã nhắc trước đó, chỉ có một (the sun, the "
            "government), hoặc có cụm xác định phía sau (the number of students).",
            "Không dùng mạo từ với danh từ không đếm được hoặc số nhiều khi nói chung: \"Education is important\", "
            "\"Cars cause pollution\".",
            "Trong Task 1: \"the number of\", \"the percentage of\", \"the proportion of\" luôn có \"the\".",
        ]), [
        mc("______ education is a basic right.", ["The", "An", "(no article)"], 2,
           "Danh từ không đếm được nói chung không dùng mạo từ."),
        mc("It took ______ hour to finish.", ["a", "an", "the"], 1, "\"hour\" bắt đầu bằng âm nguyên âm."),
        mc("______ number of cars has doubled.", ["A", "The", "(no article)"], 1, "\"the number of\"."),
        fb("She works at ______ university in Hanoi. (one word)", ["a"],
           "\"university\" bắt đầu bằng âm /j/ (phụ âm) nên dùng \"a\"."),
    ], fixes=["ERR_ARTICLE"]),

    lesson("VERB_TENSE", "Thì và dạng động từ", "Verb tenses and verb forms", (4, 6), "Verb Tenses and Forms", (
        "Chọn thì và dạng động từ", [
            "Task 1 với năm trong quá khứ dùng quá khứ đơn (rose, fell). Dự đoán tương lai dùng \"is expected / "
            "predicted to\". Quy trình dùng hiện tại đơn bị động (is heated, are packed).",
            "Task 2 chủ yếu dùng hiện tại đơn cho sự thật chung, hiện tại hoàn thành cho thay đổi đến nay (has "
            "increased).",
            "Dạng động từ: sau \"enjoy, avoid, suggest\" dùng V-ing; sau \"want, decide, plan\" dùng to V; sau "
            "động từ khuyết thiếu (can, should, must) dùng động từ nguyên mẫu.",
            "Lỗi hay gặp: \"should to do\", \"avoid to eat\", \"has increase\".",
        ]), [
        mc("In 2010, sales ______ by 20%.", ["rise", "rose", "have risen"], 1, "Năm trong quá khứ: quá khứ đơn."),
        mc("Governments should ______ more in schools.", ["to invest", "invest", "investing"], 1,
           "Sau \"should\" là động từ nguyên mẫu."),
        mc("Many people avoid ______ fast food.", ["eat", "to eat", "eating"], 2, "\"avoid\" + V-ing."),
        fb("Since 2000, the population has ______ (increase) steadily. (one word)", ["increased"],
           "Hiện tại hoàn thành: has + V3."),
    ], fixes=["ERR_VERB_TENSE", "ERR_VERB_FORM"]),

    lesson("AGREEMENT", "Hòa hợp chủ - vị và số nhiều", "Subject-verb agreement and plurals", (4, 6),
           "Agreement", (
        "Hòa hợp chủ ngữ - động từ", [
            "Chủ ngữ số ít đi với động từ số ít: \"The number of students is rising.\" Chủ ngữ số nhiều đi với "
            "động từ số nhiều: \"A number of students are absent.\"",
            "Chủ ngữ dài: tìm danh từ chính. \"The quality of the schools is good\" (chủ ngữ là \"quality\").",
            "Danh từ đếm được số nhiều cần -s: \"many countries\", \"two problems\". Danh từ không đếm được không có "
            "-s: information, advice, equipment, research.",
            "Người Việt hay quên -s vì tiếng Việt không chia số nhiều. Hãy soát lại sau \"many, several, a few, "
            "two...\".",
        ]), [
        mc("The number of tourists ______ increased.", ["have", "has", "are"], 1,
           "Chủ ngữ chính là \"The number\" (số ít)."),
        mc("Many ______ face this problem.", ["country", "countries", "country's"], 1, "Sau \"many\" là danh từ số nhiều."),
        mc("Which noun is uncountable?", ["advice", "suggestion", "idea"], 0, "\"advice\" không đếm được."),
        fb("The quality of these products ______ very high. (is / are)", ["is"],
           "Danh từ chính là \"quality\" (số ít)."),
    ], fixes=["ERR_SVA", "ERR_NOUN_NUM"]),

    lesson("PREPOSITION", "Giới từ hay dùng", "Common prepositions", (5, 6), "Prepositions", (
        "Giới từ trong IELTS", [
            "Task 1: \"increase by 10%\" (tăng thêm 10%) khác \"increase to 10%\" (tăng lên mức 10%); \"in 2010\", "
            "\"between 2000 and 2010\", \"from 5 to 10\".",
            "Động từ + giới từ: depend on, focus on, contribute to, result in, benefit from, deal with.",
            "Tính từ + giới từ: responsible for, aware of, interested in, similar to, different from.",
            "Học giới từ theo cụm, không dịch từ tiếng Việt (\"phụ thuộc vào\" là \"depend on\", không phải "
            "\"depend in\").",
        ]), [
        mc("Prices rose ______ 5% (they went up 5 percentage points more).", ["by", "to", "at"], 0,
           "\"by\" chỉ mức chênh lệch."),
        mc("Success depends ______ hard work.", ["in", "on", "of"], 1, "\"depend on\"."),
        mc("Parents are responsible ______ their children.", ["for", "of", "to"], 0, "\"responsible for\"."),
        fb("Smoking can result ______ serious illness. (one word)", ["in"], "\"result in\": dẫn đến."),
    ], fixes=["ERR_PREP"]),

    lesson("COMPLEX_SENTENCE", "Câu phức và trật tự từ", "Complex sentences and word order", (5, 7),
           "Complex Sentences", (
        "Câu phức", [
            "Câu phức có một mệnh đề chính và ít nhất một mệnh đề phụ, nối bằng although, because, while, which, "
            "who, if, when.",
            "Mệnh đề quan hệ: \"Cities which invest in public transport have less traffic.\" Mệnh đề nhượng bộ: "
            "\"Although cars are convenient, they pollute the air.\"",
            "Lỗi hay gặp: câu thiếu mệnh đề chính (\"Because many people live in cities.\"), dùng cả although "
            "và but trong một câu, và sai trật tự từ trong câu hỏi gián tiếp (\"I don't know what is the "
            "answer\" → \"what the answer is\").",
            "Trật tự tính từ và trạng từ: trạng từ tần suất đứng trước động từ thường (\"People often use...\").",
        ]), [
        mc("Which is a complete sentence?", [
            "Because many people live in cities.",
            "Because many people live in cities, housing is expensive.",
            "Although housing is expensive, but people stay."], 1, "Câu B có cả mệnh đề phụ và mệnh đề chính."),
        mc("Which sentence has the correct word order?", [
            "I don't know what is the reason.",
            "I don't know what the reason is.",
            "I don't know what reason is the."], 1, "Câu hỏi gián tiếp giữ trật tự chủ ngữ + động từ."),
        mc("Choose the correct sentence.", [
            "People use often their phones at night.",
            "People often use their phones at night.",
            "Often people their phones use at night."], 1, "Trạng từ tần suất đứng trước động từ thường."),
        fb("______ the weather was bad, we went out. (one word)", ["Although", "Though"],
           "Mệnh đề nhượng bộ với Although."),
    ], fixes=["ERR_SENT_STRUCTURE", "ERR_WORD_ORDER"]),

    lesson("PUNCTUATION", "Dấu câu", "Punctuation", (5, 7), "Punctuation", (
        "Dấu phẩy và dấu chấm", [
            "Không nối hai câu hoàn chỉnh chỉ bằng dấu phẩy (comma splice): \"Cars are useful, they pollute.\" "
            "Sửa: dùng dấu chấm, dấu chấm phẩy, hoặc thêm \"but\".",
            "Dấu phẩy sau từ nối đầu câu (However, In addition,) và sau mệnh đề phụ đứng đầu (\"Although it was "
            "cold, we went out.\").",
            "Mệnh đề quan hệ không xác định có dấu phẩy: \"Hanoi, which is the capital, is busy.\"",
            "Không đặt dấu phẩy giữa chủ ngữ và động từ.",
        ]), [
        mc("Which sentence is punctuated correctly?", [
            "Cars are useful, they cause pollution.",
            "Cars are useful, but they cause pollution.",
            "Cars are useful but, they cause pollution."], 1, "Thêm \"but\" để nối hai mệnh đề độc lập."),
        mc("Choose the correct sentence.", [
            "However the plan failed.",
            "However, the plan failed.",
            "However the, plan failed."], 1, "Dấu phẩy sau \"However\" ở đầu câu."),
        mc("Choose the correct sentence.", [
            "The students in my class, work hard.",
            "The students in my class work hard.",
            "The students, in my class work hard."], 1, "Không đặt dấu phẩy giữa chủ ngữ và động từ."),
        fb("London, ______ is the capital of the UK, is very expensive. (one word)", ["which"],
           "Mệnh đề quan hệ không xác định dùng \"which\" và có dấu phẩy."),
    ], fixes=["ERR_PUNCT"]),

    lesson("GRAMMAR_RANGE", "Đa dạng cấu trúc ngữ pháp", "Grammatical range", (7, 8), "Grammatical Range", (
        "Cấu trúc nâng cao (band 7-8)", [
            "Band 7 cần \"a variety of complex structures\" và nhiều câu không lỗi. Vài cấu trúc nên có: câu điều "
            "kiện (If governments invested more, ...), mệnh đề quan hệ rút gọn (People living in cities...), "
            "bị động (It is widely believed that...).",
            "Cấu trúc nhấn mạnh: \"It is not until... that...\", \"What matters most is...\", đảo ngữ \"Not only "
            "does it..., but it also...\".",
            "Mệnh đề danh từ: \"Whether this policy works depends on...\"",
            "Độ chính xác vẫn quan trọng: dùng ít cấu trúc nhưng đúng tốt hơn nhiều cấu trúc mà sai.",
        ]), [
        mc("Which sentence uses inversion correctly?", [
            "Not only it reduces costs, but it also saves time.",
            "Not only does it reduce costs, but it also saves time.",
            "Not only reduces it costs, but also saves time."], 1, "Đảo ngữ: Not only + trợ động từ + chủ ngữ."),
        mc("If governments ______ more in education, crime would fall.", ["invest", "invested", "will invest"], 1,
           "Câu điều kiện loại 2: If + quá khứ đơn, would + V."),
        mc("Which is a reduced relative clause?", [
            "People who live in cities...",
            "People living in cities...",
            "People they live in cities..."], 1, "\"living\" thay cho \"who live\"."),
        fb("It is widely ______ (believe) that exercise improves mood. (one word)", ["believed"],
           "Bị động \"It is widely believed that...\"."),
    ]),

    # ----------------------------------------------------------------------------------- Speaking: Fluency
    lesson("FLUENCY", "Nói trôi chảy", "Speaking fluently", (5, 7), "Fluency", (
        "Độ trôi chảy khi nói", [
            "Fluency không có nghĩa là nói nhanh. Giám khảo nghe xem bạn có nói liên tục, không ngắt quãng dài "
            "và không tự sửa quá nhiều.",
            "Ngập ngừng để nghĩ ý (\"Hmm, that's a difficult question...\") được chấp nhận; ngập ngừng để tìm từ "
            "thì bị trừ điểm. Khi quên từ, hãy diễn đạt vòng (\"the thing you use to...\").",
            "Dùng cụm câu chuẩn bị sẵn để có thời gian nghĩ: \"Well, I'd say that...\", \"To be honest...\", "
            "\"Let me think...\".",
            "Luyện tập: nói 1-2 phút mỗi ngày về một chủ đề, ghi âm và nghe lại các chỗ dừng lâu.",
        ]), [
        mc("Which hesitation is acceptable to an examiner?", [
            "Stopping for 10 seconds to find a word",
            "\"Well, that's an interesting question...\" while thinking of an idea",
            "Repeating the same word five times"], 1, "Ngập ngừng để nghĩ ý, dùng cụm tự nhiên, là chấp nhận được."),
        mc("You forget the word \"refrigerator\". What should you do?", [
            "Stop and stay silent", "Say \"the thing we use to keep food cold\"", "Switch to Vietnamese"], 1,
           "Diễn đạt vòng giúp giữ mạch nói."),
        mc("Fluency mainly means ______.", [
            "speaking very fast", "speaking continuously without long pauses", "using difficult words"], 1,
           "Fluency là nói liên tục, không ngắt quãng dài."),
        fb("\"Let me ______ ...\" gives you time to think. (one word)", ["think", "see"],
           "\"Let me think\" hoặc \"Let me see\"."),
    ]),

    lesson("DISCOURSE_MARKER", "Từ nối khi nói", "Spoken discourse markers", (5, 6), "Discourse Markers", (
        "Từ nối trong Speaking", [
            "Từ nối khi nói khác với khi viết. Tự nhiên hơn: \"Well\", \"Actually\", \"I mean\", \"On top of "
            "that\", \"The thing is\", \"Having said that\".",
            "Tránh dùng từ nối quá trang trọng như \"Furthermore\", \"Moreover\" liên tục khi nói, nghe như đọc "
            "bài viết.",
            "Chức năng: bắt đầu câu trả lời (Well...), thêm ý (Also, On top of that), đối lập (But then again, "
            "Having said that), ví dụ (For instance, Like...), kết thúc (So, all in all...).",
            "Lạm dụng một từ (\"and then... and then...\") làm giảm điểm Fluency & Coherence.",
        ]), [
        mc("Which marker sounds most natural at the start of a spoken answer?", [
            "Furthermore,", "Well,", "In conclusion,"], 1, "\"Well\" là cách mở đầu tự nhiên khi nói."),
        mc("Which marker introduces a contrast in speech?", [
            "Having said that,", "On top of that,", "For instance,"], 0, "\"Having said that\" = tuy vậy."),
        mc("What is the problem with \"and then... and then... and then...\"?", [
            "Overuse of one linker", "Wrong tense", "Too formal"], 0, "Lạm dụng một từ nối."),
        fb("On ______ of that, the city is very safe. (one word)", ["top"], "\"On top of that\" = thêm vào đó."),
    ], fixes=["ERR_LINKER_OVERUSE"]),

    lesson("ANSWER_EXTEND", "Mở rộng câu trả lời", "Extending your answers", (4, 6), "Extending Answers", (
        "Trả lời đủ dài", [
            "Part 1: trả lời 2-3 câu. Part 3: 4-6 câu. Trả lời \"Yes, I do.\" rồi dừng là câu trả lời quá ngắn.",
            "Công thức mở rộng: trả lời trực tiếp → lý do (because...) → ví dụ (for example...) → thêm chi tiết "
            "hoặc so sánh (but in the past...).",
            "Ví dụ: \"Do you like reading?\" → \"Yes, I do, especially novels. I find them relaxing after a long "
            "day. For example, I'm reading a Murakami book at the moment.\"",
            "Part 2: dùng 1 phút chuẩn bị để ghi từ khóa cho từng gợi ý và nói đủ 2 phút.",
        ]), [
        mc("\"Do you like cooking?\" Which answer is best extended?", [
            "Yes.",
            "Yes, I do. It helps me relax, and I often cook for my family at weekends.",
            "Cooking."], 1, "Câu B có trả lời, lý do và ví dụ."),
        mc("What comes after the direct answer in the extension formula?", [
            "A reason", "Silence", "A new question"], 0, "Sau câu trả lời trực tiếp là lý do."),
        mc("How long should you speak in Part 2?", ["About 20 seconds", "Up to 2 minutes", "10 minutes"], 1,
           "Part 2 nói tối đa 2 phút."),
        fb("Give a reason with \"______ ...\" to extend your answer. (one word)", ["because"],
           "\"because\" để thêm lý do."),
    ], fixes=["ERR_SHORT_ANSWER"]),

    # ----------------------------------------------------------------------------------- Speaking: Pronunciation
    lesson("SOUND", "Phát âm âm cuối và âm khó", "Final sounds and difficult sounds", (4, 6), "Sounds", (
        "Âm cuối và các âm người Việt hay nhầm", [
            "Người Việt hay bỏ âm cuối vì tiếng Việt ít phụ âm cuối: \"rice\" và \"rise\", \"cats\" và \"cat\" "
            "nghe giống nhau. Bỏ âm cuối làm sai cả ngữ pháp (số nhiều, quá khứ).",
            "Đuôi -s/-es: /s/ sau âm vô thanh (cats, books), /z/ sau âm hữu thanh (dogs, plays), /ɪz/ sau âm "
            "rít (buses, watches).",
            "Đuôi -ed: /t/ sau âm vô thanh (watched, helped), /d/ sau âm hữu thanh (played, lived), /ɪd/ sau /t/ "
            "và /d/ (wanted, needed).",
            "Các cặp âm dễ nhầm: /θ/ - /s/ (think - sink), /ʃ/ - /s/ (ship - sip), /iː/ - /ɪ/ (sheep - ship).",
            ("Đọc to", "She watched the buses. He thinks the books are useful. They played and laughed."),
        ]), [
        mc("How is the -ed in \"watched\" pronounced?", ["/t/", "/d/", "/ɪd/"], 0, "Sau âm vô thanh /tʃ/ đọc là /t/."),
        mc("How is the -es in \"buses\" pronounced?", ["/s/", "/z/", "/ɪz/"], 2, "Sau âm rít /s/ đọc là /ɪz/."),
        mc("Which pair differs only in the first sound /θ/ - /s/?", [
            "think - sink", "ship - sheep", "cat - cats"], 0, "think /θ/ và sink /s/."),
        fb("The -ed in \"wanted\" is pronounced /______/. (write: t, d or id)", ["id", "ɪd"],
           "Sau /t/ đọc là /ɪd/."),
    ], fixes=["ERR_MISPRONOUNCE", "ERR_FINAL_SOUND"]),

    lesson("WORD_STRESS", "Trọng âm từ", "Word stress", (5, 7), "Word Stress", (
        "Quy tắc trọng âm", [
            "Sai trọng âm có thể làm người nghe không nhận ra từ, dù các âm đều đúng.",
            "Từ có đuôi -tion, -sion, -ic, -ical: trọng âm rơi vào âm tiết ngay trước đuôi: eduCAtion, "
            "ecoNOMic, poLItical.",
            "Danh từ và động từ cùng dạng: danh từ nhấn âm đầu (REcord, PREsent), động từ nhấn âm sau (reCORD, "
            "preSENT).",
            "Đuôi -ity, -ogy, -graphy: nhấn âm tiết thứ ba từ cuối lên: uniVERsity, techNOLogy, phoTOgraphy.",
            ("Đọc to", "education, economic, technology, photography, a REcord, to reCORD"),
        ]), [
        mc("Where is the stress in \"education\"?", ["E-du-ca-tion", "e-du-CA-tion", "e-DU-ca-tion"], 1,
           "Âm tiết trước -tion: CA."),
        mc("Where is the stress in \"technology\"?", ["TECH-no-lo-gy", "tech-NO-lo-gy", "tech-no-LO-gy"], 1,
           "Đuôi -logy: nhấn âm tiết thứ ba từ cuối lên: NO."),
        mc("\"I want to reCORD a song.\" Here \"record\" is ______.", ["a noun", "a verb", "an adjective"], 1,
           "Động từ nhấn âm thứ hai."),
        fb("In \"economic\", the stressed syllable is ______. (write it)", ["nom", "NOM"],
           "e-co-NOM-ic: âm tiết trước -ic."),
    ], fixes=["ERR_WORD_STRESS"]),

    lesson("INTONATION", "Ngữ điệu và nhấn câu", "Intonation and sentence stress", (6, 8), "Intonation", (
        "Ngữ điệu", [
            "Giọng đều đều (monotone) làm người nghe khó theo dõi ý và nghe thiếu tự tin.",
            "Xuống giọng ở cuối câu kể và câu hỏi Wh- (What do you do? ↘). Lên giọng ở câu hỏi Yes/No (Do you "
            "like it? ↗) và khi liệt kê chưa xong (apples ↗, oranges ↗ and bananas ↘).",
            "Nhấn câu: nhấn từ mang nội dung (danh từ, động từ chính, tính từ), đọc lướt từ chức năng (a, the, "
            "to, of): \"I WENT to the MARKET to BUY some FRUIT.\"",
            "Nhấn từ quan trọng để làm nổi ý: \"I didn't say SHE took it\" khác \"I didn't say she TOOK it\".",
            ("Đọc to", "Do you like living here? ↗ What do you do in your free time? ↘ I like reading, cooking ↗ "
                       "and swimming ↘."),
        ]), [
        mc("Which question usually ends with a rising tone?", [
            "What is your name?", "Do you live in Hanoi?", "Where do you work?"], 1, "Câu hỏi Yes/No lên giọng."),
        mc("Which words are usually stressed in a sentence?", [
            "Content words like nouns and main verbs", "Articles like a and the", "Prepositions like to and of"], 0,
           "Nhấn từ nội dung."),
        mc("\"I went to the market to buy fruit.\" Which word is NOT normally stressed?", [
            "went", "market", "the"], 2, "\"the\" là từ chức năng nên đọc lướt."),
        fb("Speaking with a flat, unchanging voice is called ______. (one word)", ["monotone"],
           "Giọng đều đều: monotone."),
    ], fixes=["ERR_MONOTONE"]),

    lesson("CONNECTED_SPEECH", "Nối âm và nuốt âm", "Connected speech", (7, 8), "Connected Speech", (
        "Nối âm (band 8)", [
            "Người bản ngữ nối các từ với nhau: phụ âm cuối nối với nguyên âm đầu của từ sau: \"turn_on\" "
            "nghe như \"tur-non\", \"an_apple\" như \"a-napple\".",
            "Nuốt âm: /t/ và /d/ giữa hai phụ âm thường bị lược: \"next day\" nghe như \"nex day\", \"last "
            "week\" như \"las week\".",
            "Dạng yếu: từ chức năng đọc nhẹ với âm /ə/: \"to\" /tə/, \"for\" /fə/, \"can\" /kən/ trong \"I can "
            "swim\".",
            "Band 8 Pronunciation dùng linh hoạt các đặc điểm này; nhưng rõ ràng vẫn quan trọng hơn bắt chước "
            "giọng bản ngữ.",
            ("Đọc to", "I'll pick_it_up next week. Turn_it_off. I can swim, but I can't dive."),
        ]), [
        mc("In \"turn on\", what usually happens?", [
            "The /n/ links to the vowel of \"on\"", "There is a long pause between the words", "\"on\" is silent"], 0,
           "Phụ âm cuối nối với nguyên âm đầu của từ sau."),
        mc("In \"next day\", which sound is often dropped?", ["/n/", "/t/", "/d/"], 1, "/t/ giữa hai phụ âm bị lược."),
        mc("In \"I can swim\", \"can\" is usually pronounced ______.", ["/kæn/", "/kən/", "/kɑːnt/"], 1,
           "Dạng yếu /kən/ khi không nhấn."),
        fb("Weak forms often use the vowel sound /______/. (one symbol: ə)", ["ə", "schwa"],
           "Âm schwa /ə/."),
    ]),
]

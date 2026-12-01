"""Band 4 foundation drills: the basics a band 4 learner needs before the band 5 accuracy SubSkills."""
from dsl import fb, mc, res

DRILL = "Choose the correct answer or write the missing word."

RESOURCES = [
    res("RES_B4_SENTENCE_01", "drill", "Nền tảng: câu đơn đúng cấu trúc", "Foundation: basic sentences", (4, 5),
        "Foundation Drill - Basic Sentences", DRILL, [
            mc("Choose the complete sentence.", ["My city very big.", "My city is very big.", "My city big very."], 1,
               "Câu cần động từ: \"is\"."),
            mc("Choose the complete sentence.", [
                "Many people in the city.", "Many people live in the city.", "Live many people the city."], 1,
               "Chủ ngữ + động từ + phần còn lại."),
            mc("Choose the correct sentence.", ["I very like music.", "I like music very much.", "I like very music."],
               1, "\"very much\" đứng cuối câu."),
            mc("Choose the correct sentence.", [
                "There are many parks in my town.", "It has many parks in my town.", "Have many parks in my town."], 0,
               "Dùng \"There are\" để nói có cái gì ở đâu."),
            fb("My brother ______ a teacher. (one word)", ["is"], "Câu cần động từ \"to be\"."),
            fb("There ______ a big market near my house. (is / are)", ["is"], "\"a market\" số ít: There is."),
        ], practices=["SUB_COMPLEX_SENTENCE"], fixes=["ERR_SENT_STRUCTURE"]),

    res("RES_B4_PRESENT_PAST_01", "drill", "Nền tảng: hiện tại đơn và quá khứ đơn", "Foundation: present and past "
        "simple", (4, 5), "Foundation Drill - Present and Past Simple", DRILL, [
            mc("She ______ to work every day.", ["go", "goes", "going"], 1, "Ngôi thứ ba số ít: goes."),
            mc("Yesterday I ______ my grandparents.", ["visit", "visited", "visiting"], 1, "\"Yesterday\": quá khứ đơn."),
            mc("He ______ like spicy food.", ["don't", "doesn't", "not"], 1, "Phủ định ngôi thứ ba: doesn't."),
            mc("Last year we ______ to Da Nang.", ["go", "went", "goed"], 1, "Quá khứ của \"go\" là \"went\"."),
            fb("My parents ______ (live) in Hue now. (one word)", ["live"], "Chủ ngữ số nhiều, hiện tại đơn: live."),
            fb("I ______ (buy) a new phone last month. (one word)", ["bought"], "Quá khứ của \"buy\" là \"bought\"."),
        ], practices=["SUB_VERB_TENSE"], fixes=["ERR_VERB_TENSE"]),

    res("RES_B4_NOUNS_01", "drill", "Nền tảng: danh từ số nhiều và a/an", "Foundation: plural nouns and a/an",
        (4, 5), "Foundation Drill - Plural Nouns and A/An", DRILL, [
            mc("I have two ______.", ["brother", "brothers", "brother's"], 1, "Sau \"two\" là danh từ số nhiều."),
            mc("She is ______ engineer.", ["a", "an", "(no article)"], 1, "Trước âm nguyên âm dùng \"an\"."),
            mc("There are many ______ in the city.", ["bus", "buses", "busses"], 1, "bus → buses."),
            mc("I need some ______.", ["informations", "information", "an information"], 1,
               "\"information\" không đếm được."),
            fb("He bought ______ umbrella. (a / an)", ["an"], "\"umbrella\" bắt đầu bằng âm nguyên âm."),
            fb("Three ______ (child) are playing in the park. (one word)", ["children"], "child → children."),
        ], practices=["SUB_AGREEMENT", "SUB_ARTICLE"], fixes=["ERR_NOUN_NUM", "ERR_ARTICLE"]),

    res("RES_B4_LINKING_01", "drill", "Nền tảng: and / but / because / so", "Foundation: and / but / because / so", (4, 5),
        "Foundation Drill - Basic Linking Words", DRILL, [
            mc("I like tea, ______ I don't like coffee.", ["and", "but", "so"], 1, "Hai ý đối lập: but."),
            mc("I was tired, ______ I went to bed early.", ["because", "but", "so"], 2, "Kết quả: so."),
            mc("I stayed home ______ it was raining.", ["because", "so", "and"], 0, "Lý do: because."),
            mc("She plays the guitar ______ sings.", ["and", "but", "because"], 0, "Thêm ý: and."),
            fb("He studied hard, ______ he passed the exam. (one word)", ["so"], "Kết quả: so."),
            fb("I like my town ______ it is quiet. (one word)", ["because", "as", "since"], "Lý do: because."),
        ], practices=["SUB_LINKING"], fixes=["ERR_LINKER_MISUSE"]),
]

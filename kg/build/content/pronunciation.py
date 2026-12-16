"""Pronunciation and fluency: drills for the sound errors, strategies for the fluency habits (not remediable by a
drill). Pronunciation drills have an auto-graded part and a read-aloud part for self-practice (no model audio yet;
a graded read-aloud needs the pronunciation scorer to accept a reference text, planned for the next phase)."""
from dsl import fb, mc, res

READ_ALOUD = "Answer the questions, then read the sentences in the text aloud and record yourself."

RESOURCES = [
    res("RES_P_FINAL_SOUND_01", "drill", "Luyện âm cuối -s và -ed", "Final sounds -s and -ed drill", (4, 6),
        "Pronunciation Drill - Final Sounds", READ_ALOUD, [
            mc("How is the -s in \"books\" pronounced?", ["/s/", "/z/", "/ɪz/"], 0, "Sau âm vô thanh /k/ đọc /s/."),
            mc("How is the -s in \"plays\" pronounced?", ["/s/", "/z/", "/ɪz/"], 1, "Sau nguyên âm đọc /z/."),
            mc("How is the -es in \"watches\" pronounced?", ["/s/", "/z/", "/ɪz/"], 2, "Sau âm /tʃ/ đọc /ɪz/."),
            mc("How is the -ed in \"lived\" pronounced?", ["/t/", "/d/", "/ɪd/"], 1, "Sau âm hữu thanh /v/ đọc /d/."),
            mc("How is the -ed in \"helped\" pronounced?", ["/t/", "/d/", "/ɪd/"], 0, "Sau âm vô thanh /p/ đọc /t/."),
            mc("Which word ends with the sound /ɪd/?", ["needed", "cleaned", "laughed"], 0, "Sau /d/ đọc /ɪd/."),
        ], passage=("Read aloud: final sounds", [
            "Đọc rõ âm cuối của từng từ, đặc biệt đuôi -s và -ed. Ghi âm và nghe lại xem đã đọc đủ chưa.",
            ("1", "My parents worked in two different cities."),
            ("2", "She watches the news and reads three books a month."),
            ("3", "We needed more desks, so the school ordered new ones."),
            ("4", "He helped his friends and played games with them."),
            ("5", "Prices rose last week and the shops closed early."),
        ]), practices=["SUB_SOUND"], fixes=["ERR_FINAL_SOUND"]),

    res("RES_P_SOUNDS_01", "drill", "Luyện cặp âm dễ nhầm", "Minimal pairs drill", (4, 7),
        "Pronunciation Drill - Minimal Pairs", READ_ALOUD, [
            mc("Which word has the sound /θ/?", ["three", "tree", "free"], 0, "\"three\" bắt đầu bằng /θ/."),
            mc("Which word has the long vowel /iː/?", ["ship", "sheep", "shop"], 1, "\"sheep\" có /iː/ dài."),
            mc("Which word starts with /ʃ/?", ["sip", "ship", "chip"], 1, "\"ship\" bắt đầu bằng /ʃ/."),
            mc("Which word has the sound /ð/?", ["then", "den", "ten"], 0, "\"then\" bắt đầu bằng /ð/."),
            mc("Which pair is a minimal pair (one sound different)?", [
                "live - leave", "live - love you", "leave - left"], 0, "/ɪ/ - /iː/ là khác biệt duy nhất."),
            mc("Which word has the sound /v/, not /w/?", ["very", "west", "wine"], 0, "\"very\" bắt đầu bằng /v/."),
        ], passage=("Read aloud: minimal pairs", [
            "Đọc từng cặp, phân biệt rõ hai âm. Đặt lưỡi giữa hai răng khi đọc /θ/ và /ð/.",
            ("1", "think - sink, three - tree, thank - tank"),
            ("2", "ship - sheep, live - leave, fill - feel"),
            ("3", "ship - sip, she - see, sure - sore"),
            ("4", "very - wary, vest - west, vine - wine"),
            ("5", "I think these three things are worth it."),
        ]), practices=["SUB_SOUND"], fixes=["ERR_MISPRONOUNCE"]),

    res("RES_P_WORD_STRESS_01", "drill", "Luyện trọng âm từ", "Word stress drill", (5, 7),
        "Pronunciation Drill - Word Stress", READ_ALOUD, [
            mc("Where is the stress in \"photography\"?", ["PHO-to-gra-phy", "pho-TO-gra-phy", "pho-to-GRA-phy"], 1,
               "Đuôi -graphy: nhấn âm tiết thứ ba từ cuối."),
            mc("Where is the stress in \"political\"?", ["PO-li-ti-cal", "po-LI-ti-cal", "po-li-TI-cal"], 1,
               "Đuôi -ical: nhấn âm tiết ngay trước."),
            mc("Where is the stress in \"environment\"?", ["EN-vi-ron-ment", "en-VI-ron-ment", "en-vi-RON-ment"], 1,
               "en-VI-ron-ment."),
            mc("\"Here is a PREsent for you.\" \"present\" is ______.", ["a noun", "a verb", "an adverb"], 0,
               "Danh từ nhấn âm đầu."),
            mc("Where is the stress in \"university\"?", ["U-ni-ver-si-ty", "u-ni-VER-si-ty", "u-ni-ver-SI-ty"], 1,
               "Đuôi -ity: nhấn âm tiết ngay trước -ity."),
            fb("In \"information\", the stressed syllable is ______. (write it)", ["ma", "MA"], "in-for-MA-tion."),
        ], passage=("Read aloud: word stress", [
            "Chữ in hoa là âm tiết được nhấn. Đọc to, kéo dài và lên giọng ở âm tiết đó.",
            ("1", "eduCAtion, inforMAtion, popuLAtion"),
            ("2", "ecoNOMic, poLItical, phoTOgraphy"),
            ("3", "enVIronment, deVElopment, uniVERsity"),
            ("4", "a PREsent - to preSENT, a REcord - to reCORD"),
            ("5", "The goVERNment should inVEST more in eduCAtion."),
        ]), practices=["SUB_WORD_STRESS"], fixes=["ERR_WORD_STRESS"]),

    res("RES_P_INTONATION_01", "drill", "Luyện ngữ điệu và nhấn câu", "Intonation and sentence stress drill", (6, 8),
        "Pronunciation Drill - Intonation", READ_ALOUD, [
            mc("\"Are you a student?\" The voice usually ______ at the end.", ["rises", "falls", "stays flat"], 0,
               "Câu hỏi Yes/No lên giọng."),
            mc("\"Where do you live?\" The voice usually ______ at the end.", ["rises", "falls", "stays flat"], 1,
               "Câu hỏi Wh- xuống giọng."),
            mc("In a list \"red, blue and green\", the voice falls on ______.", ["red", "blue", "green"], 2,
               "Xuống giọng ở mục cuối danh sách."),
            mc("\"I bought a NEW car.\" The stress on NEW suggests ______.", [
                "the car is new, not old", "I bought it, not borrowed it", "it is a car, not a bike"], 0,
               "Nhấn từ nào thì từ đó là thông tin quan trọng."),
            mc("Which word is stressed in \"I'd like a cup of tea\"?", ["a", "of", "tea"], 2, "\"tea\" là từ nội dung."),
            mc("Why does a monotone voice lower the score?", [
                "It is hard to follow which ideas are important", "It is too loud", "It uses wrong grammar"], 0,
               "Thiếu nhấn nhá khiến người nghe khó theo ý."),
        ], passage=("Read aloud: intonation", [
            "↗ là lên giọng, ↘ là xuống giọng. Chữ in hoa là từ được nhấn.",
            ("1", "Do you LIKE your JOB? ↗"),
            ("2", "What do you DO at the WEEKEND? ↘"),
            ("3", "I enjoy READing ↗, COOKing ↗ and SWIMming ↘."),
            ("4", "I didn't say she TOOK it. I said she BORrowed it."),
            ("5", "It was the BEST trip I've EVer HAD."),
        ]), practices=["SUB_INTONATION"], fixes=["ERR_MONOTONE"]),

    res("RES_P_CONNECTED_01", "drill", "Luyện nối âm", "Connected speech drill", (7, 8),
        "Pronunciation Drill - Connected Speech", READ_ALOUD, [
            mc("Which phrase links a final consonant to a vowel?", ["pick it up", "big dog", "red car"], 0,
               "/k/ nối với \"it\", /t/ nối với \"up\"."),
            mc("In \"last night\", the /t/ in \"last\" is often ______.", ["dropped", "doubled", "stressed"], 0,
               "/t/ giữa hai phụ âm bị lược."),
            mc("In \"a cup of tea\", \"of\" is usually pronounced ______.", ["/ɒv/", "/əv/", "/ɔːf/"], 1,
               "Dạng yếu /əv/."),
            mc("\"What do you\" in fast speech often sounds like ______.", ["/wɒt duː juː/", "/wədəjə/", "/wɒtʃ/"], 1,
               "Các từ chức năng rút gọn và nối với nhau."),
            mc("What matters more than sounding native-like?", ["Being clear", "Speaking fast", "Using slang"], 0,
               "Độ rõ ràng quan trọng nhất."),
            fb("In \"I can swim\", \"can\" uses the weak vowel /______/. (one symbol)", ["ə", "schwa"],
               "Dạng yếu /kən/."),
        ], passage=("Read aloud: connected speech", [
            "Dấu _ là chỗ nối âm. Đọc liền, không dừng giữa hai từ.",
            ("1", "Turn_it_off and put_it_away."),
            ("2", "I'll see you nex(t) week, not las(t) week."),
            ("3", "Can_I have_a cup_of tea?"),
            ("4", "Wha(t) do you think_about_it?"),
            ("5", "I can swim, but I can't dive."),
        ]), practices=["SUB_CONNECTED_SPEECH"]),

    res("RES_S_PAUSE_STRAT_01", "strategy", "Mẹo tránh ngập ngừng lâu", "Strategies against long pauses", (4, 7),
        "Speaking Strategy - Avoiding Long Pauses", "Read the strategies, then answer the questions.", [
            mc("You need a few seconds to think. Which phrase helps?", [
                "\"That's an interesting question. Let me think...\"", "\"...\" (silence)", "\"I don't know.\""], 0,
               "Cụm câu \"mua thời gian\" giữ mạch nói."),
            mc("You cannot remember a word. What should you do?", [
                "Stop speaking", "Describe it with other words", "Ask the examiner to wait"], 1,
               "Diễn đạt vòng thay vì dừng lại."),
            mc("Which preparation helps most with fluency?", [
                "Learning long answers by heart",
                "Speaking for 1-2 minutes every day and recording yourself",
                "Reading grammar books only"], 1, "Luyện nói hằng ngày và nghe lại bản ghi."),
            mc("In Part 2, what should you write during the 1-minute preparation?", [
                "A full script", "Key words for each prompt", "Nothing"], 1,
               "Ghi từ khóa, không viết cả bài."),
            fb("\"Well, I've never really ______ about that before, but...\" (one word)", ["thought"],
               "Cụm tự nhiên để có thời gian nghĩ."),
        ], passage=("Strategies: keep talking", [
            "Ngập ngừng lâu (hơn 3-4 giây) thường do tìm từ hoặc chưa có ý. Đây là thói quen, cải thiện bằng luyện "
            "nói đều đặn chứ không phải một bài tập ngữ pháp.",
            ("1", "Dùng cụm mua thời gian: \"Well...\", \"Let me think...\", \"That's a good question...\"."),
            ("2", "Quên từ thì diễn đạt vòng: \"the place where you borrow books\" thay cho \"library\"."),
            ("3", "Có sẵn khung trả lời: ý chính → lý do → ví dụ, để luôn biết nói gì tiếp."),
            ("4", "Mỗi ngày nói 1-2 phút về một chủ đề, ghi âm, đánh dấu chỗ dừng lâu và nói lại."),
        ]), practices=["SUB_FLUENCY"], fixes=["ERR_LONG_PAUSE"]),

    res("RES_S_SELFCORR_STRAT_01", "strategy", "Mẹo giảm tự sửa khi nói", "Strategies against over-correction",
        (5, 7), "Speaking Strategy - Less Self-Correction", "Read the strategies, then answer the questions.", [
            mc("You make a small grammar slip while speaking. What is usually best?", [
                "Keep going if the meaning is clear", "Stop and repeat the whole sentence", "Apologise"], 0,
               "Lỗi nhỏ không ảnh hưởng nghĩa thì cứ nói tiếp."),
            mc("When is self-correction useful?", [
                "When the mistake changes the meaning", "After every word", "Never"], 0,
               "Chỉ tự sửa khi lỗi làm sai nghĩa."),
            mc("Which habit causes many repetitions (\"I... I... I think\")?", [
                "Planning the whole sentence before starting", "Speaking in short idea units", "Using fillers"], 0,
               "Cố nghĩ trọn câu trước khi nói dễ gây lặp từ."),
            mc("Which way of speaking reduces self-correction?", [
                "Short, simple idea units joined together", "Very long complex sentences", "Memorised scripts"], 0,
               "Nói theo cụm ý ngắn giúp ít phải sửa."),
            fb("Correct yourself only if the mistake changes the ______. (one word)", ["meaning"],
               "Lỗi đổi nghĩa mới cần sửa."),
        ], passage=("Strategies: fewer restarts", [
            "Tự sửa nhiều và lặp lại (\"I go... I went... I have gone\") làm giảm Fluency & Coherence. Đây là thói "
            "quen cầu toàn khi nói, cải thiện dần bằng luyện tập.",
            ("1", "Lỗi nhỏ không đổi nghĩa: bỏ qua và nói tiếp."),
            ("2", "Nói theo cụm ý ngắn (\"I live in Hanoi. It's busy, but I love it.\")."),
            ("3", "Luyện các cấu trúc hay dùng đến mức tự động (thì quá khứ, so sánh) để ít phải nghĩ."),
            ("4", "Ghi âm, đếm số lần tự sửa trong 1 phút và cố giảm dần."),
        ]), practices=["SUB_FLUENCY"], fixes=["ERR_SELF_CORRECTION"]),
]

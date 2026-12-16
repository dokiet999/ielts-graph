"""Builds the band-tier courses: V26__seed_band_courses.sql.

Each skill course gets five band sections (below 4.0 to 7.5+). The section holds the prompts of that level:
  - Writing: 15 new Task 1 prompts, 30 new Task 2 prompts and the 17 existing Task 2 prompts;
  - Speaking: 20 new prompts and the 3 existing ones;
  - Reading: the existing passages reading-02..10 (placed by a lexical difficulty score) and 6 new ones;
  - Listening: the existing recordings listening-02..10 (placed by IELTS section).
reading-01 and listening-01 stay in the introduction sections of their courses (V6).

Run: python data/courses/build_courses.py   (checks the content, then writes the migration)
"""

import json
import re
import sys
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(ROOT / "kg" / "build"))

import ontology_v1 as onto  # noqa: E402
from prompts import reading, speaking, writing_task1, writing_task2  # noqa: E402
from tiers import (DESCRIPTIONS, MIN_PER_TIER, PART3_MAX_WORDS, PERSONAL_TOPICS, READING_TYPES,  # noqa: E402
                   READING_WORDS, SOCIAL_TOPICS, SPEAKING_PARTS, TASK1_KINDS, TASK1_VALUES, TASK2_MAX_WORDS,
                   TASK2_MIN_WORDS, TASK2_TYPES, TIER, TIERS)

MIGRATIONS = ROOT / "backend" / "ielts-backend" / "ielts-backend" / "src" / "main" / "resources" / "db" / "migration"
SQL_OUT = MIGRATIONS / "V26__seed_band_courses.sql"
EXERCISES = ROOT / "data" / "exercises"
NS = uuid.UUID("8b0f7c2e-4d1a-4f6b-9e3c-5a7d2b1c0e94")

COURSES = {
    # skill: (course id, ordering of the first band section)
    "READING": ("10000000-0000-0000-0000-000000000001", 3),
    "LISTENING": ("10000000-0000-0000-0000-000000000002", 2),
    "WRITING": ("10000000-0000-0000-0000-000000000009", 1),
    "SPEAKING": ("10000000-0000-0000-0000-000000000010", 1),
}
# Writing and Speaking: the old single section keeps the mock tests and moves after the band sections
OLD_SECTIONS = {
    "WRITING": ("20000000-0000-0000-0000-000000000091", "30000000-0000-0000-0000-000000000911",
                "Đề thi thử", "Đề thi thử Writing đủ thời gian.", "Đề thi thử Writing"),
    "SPEAKING": ("20000000-0000-0000-0000-000000000101", "30000000-0000-0000-0000-000000001011",
                 "Đề thi thử", "Đề thi thử Speaking đủ ba phần.", "Đề thi thử Speaking"),
}
# Listening: IELTS section of each recording -> tier (Section 1 is the easiest, Section 4 the hardest)
LISTENING_TIERS = {"listening-02": "B0", "listening-08": "B0", "listening-04": "B1", "listening-07": "B1",
                   "listening-03": "B2", "listening-05": "B3", "listening-09": "B3", "listening-06": "B4",
                   "listening-10": "B4"}
EXISTING_READING = [f"reading-{i:02d}" for i in range(2, 11)]
READING_B3_COUNT = 4  # the hardest existing passages go to 6.5-7.0, the others to 5.5-6.0


def uid(key):
    return str(uuid.uuid5(NS, key))


def q(value):
    if value is None:
        return "NULL"
    return "'" + str(value).replace("'", "''") + "'"


def qjson(value):
    return q(json.dumps(value, ensure_ascii=False)) + "::jsonb"


def words(text):
    return len(re.findall(r"[A-Za-z0-9']+", text))


# ------------------------------------------------------------------------------------------- reading tiers

def lexical_score(exercise):
    """Mean word length, share of long words and mean sentence length: higher is harder."""
    text = " ".join(p["text"] for p in exercise["content"]["paragraphs"])
    tokens = re.findall(r"[A-Za-z']+", text)
    sentences = [s for s in re.split(r"[.!?]+", text) if s.strip()]
    mean_len = sum(len(t) for t in tokens) / len(tokens)
    long_share = sum(1 for t in tokens if len(t) >= 9) / len(tokens)
    sentence_len = len(tokens) / len(sentences)
    return round(mean_len + 10 * long_share + sentence_len / 10, 3)


def reading_tiers(existing):
    ranked = sorted(existing, key=lambda k: lexical_score(existing[k]))
    return {k: ("B3" if i >= len(ranked) - READING_B3_COUNT else "B2") for i, k in enumerate(ranked)}


def new_reading_exercise(p):
    """A new passage in the shape of data/exercises/**/*.json."""
    labelled = p.get("labelled", False)
    paragraphs = [{"label": "ABCDEFGH"[i], "text": t} if labelled else {"text": t}
                  for i, t in enumerate(p["paragraphs"])]
    groups, n = [], 0
    for g_index, g in enumerate(p["groups"], 1):
        first = n + 1
        questions = []
        for item in g["questions"]:
            n += 1
            questions.append({"questionText": item["text"], "questionType": item["type"],
                              "explanation": item["explanation"], "points": 1, "ordering": n,
                              "options": [{"optionText": o, "isCorrect": c, "point": 1 if c else 0, "ordering": i + 1}
                                          for i, (o, c) in enumerate(item["options"])]})
        groups.append({"groupTitle": f"Questions {first}-{n}" if n > first else f"Question {first}",
                       "groupInstruction": g["instruction"], "passageReference": None, "imageUrl": None,
                       "questionType": g["questions"][0]["type"], "questionRange": f"{first}-{n}",
                       "correctAnswerCount": len(questions), "ordering": g_index, "questions": questions})
    return {"title": p["title"],
            "instruction": f"You should spend about {12 if p['tier'] in ('B0', 'B1') else 20} minutes on "
                           f"Questions 1-{n}, which are based on the passage below.",
            "audioUrl": None, "content": {"passageTitle": p["passage_title"], "paragraphs": paragraphs,
                                          "topic": p["topic"]},
            "exerciseType": "PRACTICE", "skillType": "READING",
            "timeLimit": 720 if p["tier"] in ("B0", "B1") else 1200, "maxAttempts": 99, "questionGroups": groups}


# ------------------------------------------------------------------------------------------- checks

def check(existing_reading, existing_listening, placed_reading):
    kg_topics = {t[0] for t in onto.TOPICS}
    errors = []

    def need(cond, msg):
        if not cond:
            errors.append(msg)

    keys = [k for k, *_ in writing_task2.NEW] + [k for k, *_ in writing_task1.NEW] + [k for k, *_ in speaking.NEW] \
        + [p["key"] for p in reading.PASSAGES]
    need(len(keys) == len(set(keys)), "duplicate keys")

    # Writing Task 2
    for key, tier, task, topic, question in writing_task2.NEW:
        need(tier in TIER, f"{key}: unknown tier {tier}")
        need(topic in SOCIAL_TOPICS and topic in kg_topics, f"{key}: Task 2 needs a social KG topic, got {topic}")
        need(task in TASK2_TYPES[tier], f"{key}: {task} not allowed in {tier}")
        n = words(question)
        need(TASK2_MIN_WORDS[tier] <= n <= TASK2_MAX_WORDS[tier],
             f"{key}: question has {n} words, {tier} allows {TASK2_MIN_WORDS[tier]}-{TASK2_MAX_WORDS[tier]}")
        need(key in writing_task2.TITLES, f"{key}: no title")
    for tier in TIER:
        n = sum(1 for p in writing_task2.NEW if p[1] == tier)
        need(n >= MIN_PER_TIER["WRITING_T2"], f"Task 2 {tier}: {n} new prompts")
    for ex in writing_task2.EXISTING:
        need(ex in onto.EXERCISE_TOPICS, f"existing Task 2 {ex} has no topic in V24")
    # each social topic in at least 3 tiers (new and existing prompts)
    tiers_of = {t: set() for t in SOCIAL_TOPICS}
    for _, tier, _, topic, _ in writing_task2.NEW:
        tiers_of[topic].add(tier)
    for ex, tier in writing_task2.EXISTING.items():
        tiers_of.setdefault(onto.EXERCISE_TOPICS[ex], set()).add(tier)
    for topic in SOCIAL_TOPICS:
        need(len(tiers_of[topic]) >= 3, f"Task 2 topic {topic} only in tiers {sorted(tiers_of[topic])}")

    # Writing Task 1
    for key, tier, task, topic, intro, chart in writing_task1.NEW:
        kind = chart["type"]
        need(topic in kg_topics, f"{key}: unknown topic {topic}")
        need(kind in TASK1_KINDS[tier], f"{key}: {kind} not allowed in {tier}")
        expected_task = {"bar": "QT_W1_BAR", "line": "QT_W1_LINE", "pie": "QT_W1_PIE", "table": "QT_W1_TABLE",
                         "process": "QT_W1_PROCESS", "map": "QT_W1_MAP", "mixed": "QT_W1_MIXED"}[kind]
        need(task == expected_task, f"{key}: task {task} does not match chart {kind}")
        lo, hi = TASK1_VALUES[tier]
        n = writing_task1.values_of(chart)
        need(lo <= n <= hi, f"{key}: {n} values, {tier} allows {lo}-{hi}")
        if kind in ("bar", "line"):
            need(all(len(s["values"]) == len(chart["categories"]) for s in chart["series"]), f"{key}: ragged series")
        if kind == "table":
            need(all(len(r["values"]) == len(chart["columns"]) for r in chart["rows"]), f"{key}: ragged table")
        if kind == "pie":
            need(all(sum(s["value"] for s in p["slices"]) == 100 for p in chart["pies"]), f"{key}: pie != 100%")
        if kind == "mixed":
            for part in chart["parts"]:
                if part["type"] == "pie":
                    need(all(sum(s["value"] for s in p["slices"]) == 100 for p in part["pies"]),
                         f"{key}: pie != 100%")
        if kind == "process":
            need(6 <= len(chart["steps"]) <= 9, f"{key}: process needs 6-9 steps")
        if kind == "map":
            need(len(chart["maps"]) == 2 and all(len(m["features"]) >= 4 for m in chart["maps"]),
                 f"{key}: map needs two maps with 4+ features")
        if tier == "B4":
            need(kind == "mixed" or len(chart.get("series", [])) >= 3, f"{key}: 7.5+ needs several series")
        need(key in writing_task1.TITLES, f"{key}: no title")
    for tier in TIER:
        n = sum(1 for p in writing_task1.NEW if p[1] == tier)
        need(n >= MIN_PER_TIER["WRITING_T1"], f"Task 1 {tier}: {n} new prompts")
    kinds = {c["type"] for *_, c in writing_task1.NEW} | {
        p["type"] for *_, c in writing_task1.NEW if c["type"] == "mixed" for p in c["parts"]}
    need({"line", "bar", "pie", "table", "process", "map", "mixed"} <= kinds, f"Task 1 kinds: {sorted(kinds)}")

    # Speaking
    for key, tier, part, topic, title, prompt in speaking.NEW:
        need(part in SPEAKING_PARTS[tier], f"{key}: {part} not allowed in {tier}")
        if part == "QT_S_PART3":
            need(topic in SOCIAL_TOPICS, f"{key}: Part 3 needs a social topic")
            need(words(prompt) <= PART3_MAX_WORDS[tier], f"{key}: Part 3 question too long for {tier}")
        else:
            need(topic in PERSONAL_TOPICS, f"{key}: Parts 1-2 need a personal topic")
        if part == "QT_S_PART2":
            need("You should say:" in prompt and "explain" in prompt, f"{key}: cue card needs bullets")
    for tier in TIER:
        n = sum(1 for p in speaking.NEW if p[1] == tier)
        need(n >= MIN_PER_TIER["SPEAKING"], f"Speaking {tier}: {n} new prompts")
        need(any(p[1] == tier and p[2] == "QT_S_PART3" for p in speaking.NEW), f"Speaking {tier}: no Part 3")
    for ex in speaking.EXISTING:
        need(ex in onto.EXERCISE_TOPICS, f"existing Speaking {ex} has no topic in V24")

    # Reading: length and question types of every placed passage
    for key, (tier, ex) in placed_reading.items():
        n = sum(words(p["text"]) for p in ex["content"]["paragraphs"])
        lo, hi = READING_WORDS[tier]
        need(lo <= n <= hi, f"{key}: {n} words, {tier} allows {lo}-{hi}")
        types = {g["questionType"] for g in ex["questionGroups"]}
        need(types <= READING_TYPES[tier], f"{key}: types {sorted(types)} not allowed in {tier}")
        for g in ex["questionGroups"]:
            for qq in g["questions"]:
                need(any(o["isCorrect"] for o in qq["options"]), f"{key}: question without answer")
                if qq["questionType"] in ("MULTIPLE_CHOICE", "TRUE_FALSE", "MATCHING"):
                    need(sum(o["isCorrect"] for o in qq["options"]) == 1, f"{key}: one correct option expected")
    for p in reading.PASSAGES:
        if p["tier"] == "B4":
            ex = placed_reading[p["key"]][1]
            types = {g["questionType"] for g in ex["questionGroups"]}
            need({"TRUE_FALSE", "MATCHING"} <= types, f"{p['key']}: 7.5+ needs Not Given and headings")
            need(any(o["optionText"] == "NOT GIVEN" and o["isCorrect"]
                     for g in ex["questionGroups"] for qq in g["questions"] for o in qq["options"]),
                 f"{p['key']}: 7.5+ needs a NOT GIVEN answer")

    # Every tier of every course has prompts
    for tier in TIER:
        need(any(t == tier for t, _ in placed_reading.values()), f"Reading {tier}: empty")
        need(tier in LISTENING_TIERS.values(), f"Listening {tier}: empty")
    need(set(LISTENING_TIERS) == set(existing_listening), "every existing recording must be placed")

    # Existing exercise ids must exist in the earlier migrations
    text = "".join(p.read_text(encoding="utf-8") for p in MIGRATIONS.glob("V*.sql") if p != SQL_OUT)
    for ex in list(writing_task2.EXISTING) + list(speaking.EXISTING):
        need(f"'{ex}'" in text, f"exercise {ex} not found in the migrations")

    if errors:
        raise SystemExit("Content checks failed:\n  " + "\n  ".join(errors))


# ------------------------------------------------------------------------------------------- SQL

class Sql:
    def __init__(self):
        self.sections, self.lessons, self.exercises, self.questions = [], [], [], []
        self.groups, self.group_questions, self.options, self.updates = [], [], [], []

    def exercise(self, ex_id, lesson_id, title, instruction, audio, content, skill, time_limit, max_attempts,
                 ordering):
        self.exercises.append(
            f"    ({q(ex_id)}, {q(lesson_id)}, {q(title)}, {q(instruction)}, {q(audio)}, "
            f"{qjson(content) if content is not None else 'NULL'}, 'PRACTICE', '{skill}', {time_limit}, "
            f"{max_attempts}, 0, {ordering})")

    def objective(self, ex_id, ex):
        """question_groups, questions and options of a Reading/Listening exercise."""
        for g in ex["questionGroups"]:
            g_id = uid(f"{ex_id}:g{g['ordering']}")
            self.groups.append(
                f"    ({q(g_id)}, {q(ex_id)}, {q(g['groupTitle'])}, {q(g['groupInstruction'])}, "
                f"{q(g.get('passageReference'))}, {q(g.get('imageUrl'))}, '{g['questionType']}', "
                f"{q(g['questionRange'])}, {g['correctAnswerCount']}, {g['ordering']})")
            for qq in g["questions"]:
                q_id = uid(f"{ex_id}:q{qq['ordering']}")
                self.group_questions.append(
                    f"    ({q(q_id)}, {q(ex_id)}, {q(g_id)}, {q(qq['questionText'])}, '{qq['questionType']}', "
                    f"NULL, NULL, NULL, {q(qq.get('explanation'))}, {qq['points']}, {qq['ordering']})")
                for o in qq["options"]:
                    o_id = uid(q_id + ":o" + str(o["ordering"]))
                    self.options.append(
                        f"    ({q(o_id)}, {q(q_id)}, {q(o['optionText'])}, "
                        f"{'TRUE' if o['isCorrect'] else 'FALSE'}, {o.get('point', 1 if o['isCorrect'] else 0)}, "
                        f"NULL, {o['ordering']})")


def section_ids(skill, tier):
    return uid(f"section:{skill}:{tier}")


def build_sql(existing_reading, existing_listening, placed_reading):
    sql = Sql()
    lesson_of = {}
    for skill, (course_id, first_ordering) in COURSES.items():
        for i, tier in enumerate(TIERS):
            s_id = section_ids(skill, tier.key)
            sql.sections.append(
                f"    ({q(s_id)}, {q(course_id)}, {q(tier.title)}, {q(DESCRIPTIONS[skill][tier.key])}, "
                f"{first_ordering + i}, {tier.band_min}, {tier.band_max})")
            lessons = [("T1", "Writing Task 1"), ("T2", "Writing Task 2")] if skill == "WRITING" else [("", "")]
            for j, (part, name) in enumerate(lessons, 1):
                l_id = uid(f"lesson:{skill}:{tier.key}:{part}")
                title = f"{name} - {tier.title}" if name else f"Đề luyện tập {skill.title()} - {tier.title}"
                # Published content: approved, as V20 (admin content review) does for the published courses
                sql.lessons.append(f"    ({q(l_id)}, {q(s_id)}, {q(title)}, 'DOCUMENT', NULL, NULL, NULL, {j}, FALSE, "
                                   f"'APPROVED', NOW())")
                lesson_of[(skill, tier.key, part)] = l_id

    # Writing Task 2
    order = {}

    def next_order(lesson_id):
        order[lesson_id] = order.get(lesson_id, 0) + 1
        return order[lesson_id]

    for ex_id, tier in writing_task2.EXISTING.items():
        l_id = lesson_of[("WRITING", tier, "T2")]
        sql.updates.append(f"UPDATE exercises SET lesson_id = {q(l_id)}, ordering = {next_order(l_id)} "
                           f"WHERE id = {q(ex_id)};")
    for key, tier, task, topic, question in writing_task2.NEW:
        ex_id, l_id = uid(f"exercise:{key}"), lesson_of[("WRITING", tier, "T2")]
        instruction = ("You should spend about 40 minutes on this task. Write about the following topic: "
                       f"{question} Give reasons for your answer and include any relevant examples from your own "
                       "knowledge or experience. Write at least 250 words.")
        sql.exercise(ex_id, l_id, f"Writing Task 2 - {writing_task2.TITLES[key]}", instruction, None,
                     {"task": task, "topic": topic}, "WRITING", 2400, 10, next_order(l_id))
        sql.questions.append(f"    ({q(uid(f'question:{key}'))}, {q(ex_id)}, {q(question)}, 'ESSAY', 9, 1)")

    # Writing Task 1
    for key, tier, task, topic, intro, chart in writing_task1.NEW:
        ex_id, l_id = uid(f"exercise:{key}"), lesson_of[("WRITING", tier, "T1")]
        summary = "Summarise the information by selecting and reporting the main features, and make comparisons " \
                  "where relevant."
        if chart["type"] == "process":
            summary = "Summarise the information by selecting and reporting the main features."
        instruction = f"You should spend about 20 minutes on this task. {intro} {summary} Write at least 150 words."
        content = {"task": task, "topic": topic, "chart": chart, "chartText": writing_task1.chart_text(chart)}
        sql.exercise(ex_id, l_id, f"Writing Task 1 - {writing_task1.TITLES[key]}", instruction, None, content,
                     "WRITING", 1200, 10, next_order(l_id))
        sql.questions.append(f"    ({q(uid(f'question:{key}'))}, {q(ex_id)}, {q(intro + ' ' + summary)}, 'ESSAY', 9, 1)")

    # Speaking
    for ex_id, tier in speaking.EXISTING.items():
        l_id = lesson_of[("SPEAKING", tier, "")]
        sql.updates.append(f"UPDATE exercises SET lesson_id = {q(l_id)}, ordering = {next_order(l_id)} "
                           f"WHERE id = {q(ex_id)};")
    part_name = {"QT_S_PART1": "Part 1", "QT_S_PART2": "Part 2", "QT_S_PART3": "Part 3"}
    for key, tier, part, topic, title, prompt in speaking.NEW:
        ex_id, l_id = uid(f"exercise:{key}"), lesson_of[("SPEAKING", tier, "")]
        instruction = {
            "QT_S_PART1": f"Answer the following Part 1 question in 20 to 45 seconds: {prompt}",
            "QT_S_PART2": f"You have one minute to prepare, then speak for one to two minutes. {prompt}",
            "QT_S_PART3": f"Answer the following Part 3 discussion question in 45 to 90 seconds: {prompt}",
        }[part]
        sql.exercise(ex_id, l_id, f"IELTS Speaking {part_name[part]} - {title}", instruction, None,
                     {"part": part, "prompt": prompt, "topic": topic}, "SPEAKING",
                     120 if part == "QT_S_PART1" else 180, 10, next_order(l_id))
        sql.questions.append(f"    ({q(uid(f'question:{key}'))}, {q(ex_id)}, {q(prompt)}, 'SPEAKING', 9, 1)")

    # Reading and Listening
    for key, (tier, ex) in placed_reading.items():
        ex_id, l_id = uid(f"exercise:{key}"), lesson_of[("READING", tier, "")]
        sql.exercise(ex_id, l_id, ex["title"], ex["instruction"], ex.get("audioUrl"), ex["content"], "READING",
                     ex.get("timeLimit") or 1200, ex.get("maxAttempts") or 99, next_order(l_id))
        sql.objective(ex_id, ex)
    for key, tier in sorted(LISTENING_TIERS.items(), key=lambda kv: (kv[1], kv[0])):
        ex = existing_listening[key]
        ex_id, l_id = uid(f"exercise:{key}"), lesson_of[("LISTENING", tier, "")]
        sql.exercise(ex_id, l_id, ex["title"], ex["instruction"], ex.get("audioUrl"), ex["content"], "LISTENING",
                     ex.get("timeLimit") or 600, ex.get("maxAttempts") or 99, next_order(l_id))
        sql.objective(ex_id, ex)

    out = [
        "-- ============================================================",
        "-- IELTS Graph - Courses by band tier",
        "-- Migration: V26__seed_band_courses.sql",
        "-- Five band sections per skill course (below 4.0, 4.0-5.0, 5.5-6.0, 6.5-7.0, 7.5+) with the prompts of",
        "-- that level, each Writing/Speaking prompt tagged with one KG Topic (exercises.content.topic).",
        "-- Writing Task 1 prompts keep their chart in content.chart and its text for the grader in",
        "-- content.chartText. The Writing and Speaking mock tests stay in the old section, now last.",
        "-- GENERATED by data/courses/build_courses.py: edit the content there and regenerate.",
        "-- ============================================================",
        "",
        "UPDATE courses SET title = 'IELTS Writing', description = 'Practice IELTS Academic Writing Task 1 and "
        "Task 2 by band level and get AI feedback per criterion.' WHERE id = '10000000-0000-0000-0000-000000000009';",
        "",
    ]
    for skill, (s_id, l_id, s_title, s_desc, l_title) in OLD_SECTIONS.items():
        out.append(f"UPDATE sections SET title = {q(s_title)}, description = {q(s_desc)}, ordering = 6 "
                   f"WHERE id = {q(s_id)};")
        out.append(f"UPDATE lessons SET title = {q(l_title)} WHERE id = {q(l_id)};")
    out += ["",
            "INSERT INTO sections (id, course_id, title, description, ordering, band_min, band_max)",
            "VALUES", ",\n".join(sql.sections) + ";", "",
            "INSERT INTO lessons (id, section_id, title, lesson_type, video_url, video_duration, document_url, "
            "ordering, is_preview, status, reviewed_at)",
            "VALUES", ",\n".join(sql.lessons) + ";", "",
            "INSERT INTO exercises (id, lesson_id, title, instruction, audio_url, content, exercise_type, skill_type, "
            "time_limit, max_attempts, passing_score, ordering)",
            "VALUES", ",\n".join(sql.exercises) + ";", "",
            "INSERT INTO questions (id, exercise_id, question_text, question_type, points, ordering)",
            "VALUES", ",\n".join(sql.questions) + ";", "",
            "INSERT INTO question_groups (id, exercise_id, group_title, group_instruction, passage_reference, "
            "image_url, question_type, question_range, correct_answer_count, ordering)",
            "VALUES", ",\n".join(sql.groups) + ";", "",
            "INSERT INTO questions (id, exercise_id, question_group_id, question_text, question_type, image_url, "
            "audio_url, reading_passage, explanation, points, ordering)",
            "VALUES", ",\n".join(sql.group_questions) + ";", "",
            "INSERT INTO question_options (id, question_id, option_text, is_correct, point, explanation, ordering)",
            "VALUES", ",\n".join(sql.options) + ";", "",
            "-- Existing prompts move into the band sections"] + sql.updates
    return "\n".join(out) + "\n", len(sql.exercises)


def main():
    existing_reading = {k: json.loads((EXERCISES / "reading" / f"{k}.json").read_text(encoding="utf-8"))
                        for k in EXISTING_READING}
    existing_listening = {k: json.loads((EXERCISES / "listening" / f"{k}.json").read_text(encoding="utf-8"))
                          for k in LISTENING_TIERS}
    placed_reading = {k: (t, existing_reading[k]) for k, t in reading_tiers(existing_reading).items()}
    for p in reading.PASSAGES:
        placed_reading[p["key"]] = (p["tier"], new_reading_exercise(p))
    check(existing_reading, existing_listening, placed_reading)
    sql, n = build_sql(existing_reading, existing_listening, placed_reading)
    SQL_OUT.write_text(sql, encoding="utf-8", newline="\n")
    print(f"wrote {SQL_OUT.name}: {n} new exercises")
    for k in sorted(existing_reading, key=lambda k: lexical_score(existing_reading[k])):
        print(f"  {k}: score {lexical_score(existing_reading[k])} -> {placed_reading[k][0]}")


if __name__ == "__main__":
    main()

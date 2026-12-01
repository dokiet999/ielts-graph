"""Builds KG v1 from the data in this folder.

    python kg/build/build_v1.py

Writes:
  kg/data/nodes.csv, kg/data/relationships.csv   v0 rows kept as they are (IDs frozen), v1 rows regenerated
  backend/.../db/migration/V24__seed_kg_v1_resources.sql   the practice exercises behind the v1 Resources

Data: ontology_v1.py (SubSkills, ErrorTypes, Topics, band descriptors) and content/*.py (Resources with their
questions). Run it again after editing the data; the output is deterministic. Standard library only.
"""
import csv
import importlib
import json
import sys
import uuid
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))

import ontology_v1 as onto  # noqa: E402
from dsl import KINDS  # noqa: E402

NODES = ROOT / "kg/data/nodes.csv"
RELS = ROOT / "kg/data/relationships.csv"
MIGRATIONS = ROOT / "backend/ielts-backend/ielts-backend/src/main/resources/db/migration"
SQL_OUT = MIGRATIONS / "V24__seed_kg_v1_resources.sql"
CONTENT_MODULES = ["lessons", "pronunciation", "error_drills", "foundation", "stretch", "models", "strategies",
                   "topics"]

NODE_FIELDS = ["label", "id", "name_vi", "name_en", "skill", "applies_to", "task", "errant_code", "value",
               "resource_type", "sql_ref", "version", "kind", "band_min", "band_max", "remediable", "category",
               "ai_detected", "criterion", "band", "summary_en", "summary_vi", "source"]
REL_FIELDS = ["type", "from_id", "to_id", "source", "status", "version"]
NAMESPACE = uuid.UUID("5d1f3b0e-6c3a-4d8e-9b7a-2f4c1e0a9b61")  # fixed: the exercise ids never change
CONTENT_SOURCE = "KG v1 practice content (V24)"
GROUP_INSTRUCTION = {"MULTIPLE_CHOICE": "Choose the correct letter, {letters}.",
                     "FILL_BLANK": "Complete the sentence. Write the missing word(s)."}


def read_csv(path):
    with open(path, encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def write_csv(path, fields, rows):
    with open(path, "w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields, lineterminator="\n")
        w.writeheader()
        w.writerows({k: r.get(k, "") for k in fields} for r in rows)


def node(label, id, name_vi, name_en, **props):
    return {"label": label, "id": id, "name_vi": name_vi, "name_en": name_en, "version": "v1", **props}


def rel(type, a, b, source):
    return {"type": type, "from_id": a, "to_id": b, "source": source, "status": "draft", "version": "v1"}


def load_resources():
    out = []
    for name in CONTENT_MODULES:
        out += importlib.import_module(f"content.{name}").RESOURCES
    return out


# Skill of a v1 Resource made for one skill only (Writing or Speaking); empty = both. Lessons, topic word lists and
# grammar/vocabulary drills serve both skills. v0 Resources keep no skill (v0 behaviour unchanged).
SKILL_PREFIXES = {"SKILL_W": ("RES_W_", "RES_W1_", "RES_W2_", "RES_STRETCH_W", "RES_MODEL_W", "RES_STRAT_W"),
                  "SKILL_S": ("RES_S_", "RES_P_", "RES_STRETCH_S", "RES_MODEL_S", "RES_STRAT_S")}
SKILL_OVERRIDES = {"RES_L_REGISTER_01": "SKILL_W"}  # academic (written) style


def resource_skill(resource_id):
    if resource_id in SKILL_OVERRIDES:
        return SKILL_OVERRIDES[resource_id]
    for skill, prefixes in SKILL_PREFIXES.items():
        if resource_id.startswith(prefixes):
            return skill
    return ""


def exercise_id(resource_id):
    return str(uuid.uuid5(NAMESPACE, resource_id))


# ------------------------------------------------------------------------------------------------- KG CSV files
def build_kg(v0_nodes, v0_rels, resources):
    nodes = [dict(r) for r in v0_nodes]
    for r in nodes:  # new properties on the v0 ErrorTypes and Resources (IDs and v0 values unchanged)
        if r["label"] == "ErrorType":
            category, remediable = onto.ERROR_ATTRS[r["id"]]
            r.update(category=category, remediable=str(remediable).lower(), ai_detected="true")
        if r["label"] == "Resource":
            r.update(kind="drill")
    rels = [dict(r) for r in v0_rels]
    v0_band = {}  # v0 Resource bands, for band_min / band_max
    for r in v0_rels:
        if r["type"] == "SUITABLE_FOR":
            v0_band.setdefault(r["from_id"], []).append(int(r["to_id"].split("_")[1]))
    for r in nodes:
        if r["label"] == "Resource" and r["id"] in v0_band:
            r.update(band_min=min(v0_band[r["id"]]), band_max=max(v0_band[r["id"]]))

    for sid, vi, en, criteria in onto.SUBSKILLS:
        nodes.append(node("SubSkill", sid, vi, en))
        for c in criteria:
            src = onto.SPEAKING_DESCRIPTORS if c.startswith("CRIT_S_") else onto.WRITING_DESCRIPTORS
            rels.append(rel("HAS_SUBSKILL", c, sid, src))
    for a, b in onto.PREREQUISITES:
        rels.append(rel("PREREQUISITE_OF", a, b, onto.AUTHOR))
    for eid, vi, en, errant, sub, src in onto.ERRORS:
        category, remediable = onto.ERROR_ATTRS[eid]
        nodes.append(node("ErrorType", eid, vi, en, errant_code=errant, category=category,
                          remediable=str(remediable).lower(), ai_detected="false"))
        rels.append(rel("AFFECTS", eid, sub, src))
    for tid, vi, en, group in onto.TOPICS:
        nodes.append(node("Topic", tid, vi, en, category=group))
    for crit, bands in onto.DESCRIPTORS.items():
        src = onto.SPEAKING_DESCRIPTORS if crit.startswith("CRIT_S_") else onto.WRITING_DESCRIPTORS
        for band, (summary_en, summary_vi, requires) in sorted(bands.items()):
            bid = f"BD_{crit[len('CRIT_'):]}_{band}"
            crit_name = next(r["name_en"] for r in v0_nodes if r["id"] == crit)
            nodes.append(node("BandDescriptor", bid, f"{crit_name} band {band}", f"{crit_name} band {band}",
                              criterion=crit, band=band, summary_en=summary_en, summary_vi=summary_vi, source=src))
            rels += [rel("HAS_DESCRIPTOR", crit, bid, src), rel("AT_BAND", bid, f"BAND_{band}", src)]
            rels += [rel("REQUIRES", bid, s, src) for s in requires]

    for r in resources:
        nodes.append(node("Resource", r.id, r.name_vi, r.name_en, resource_type="exercise",
                          sql_ref=f"exercises:{exercise_id(r.id)}", kind=r.kind, skill=resource_skill(r.id),
                          band_min=r.bands[0], band_max=r.bands[1]))
        for t, targets in (("TEACHES", r.teaches), ("PRACTICES", r.practices), ("FIXES", r.fixes),
                           ("TARGETS", r.targets), ("ABOUT", r.topics)):
            rels += [rel(t, r.id, x, CONTENT_SOURCE) for x in targets]
        rels += [rel("SUITABLE_FOR", r.id, f"BAND_{b}", CONTENT_SOURCE) for b in range(r.bands[0], r.bands[1] + 1)]
    return nodes, rels


def check_kg(nodes, rels, resources):
    """Fails early on data mistakes (Neo4j validation runs the same rules on the loaded graph)."""
    ids = {}
    for n in nodes:
        assert n["id"] not in ids, f"duplicate id {n['id']}"
        ids[n["id"]] = n["label"]
    seen = set()
    for r in rels:
        key = (r["type"], r["from_id"], r["to_id"])
        assert key not in seen, f"duplicate relationship {key}"
        seen.add(key)
        assert r["from_id"] in ids and r["to_id"] in ids, f"unknown endpoint in {key}"
    has_sub = {(r["from_id"], r["to_id"]) for r in rels if r["type"] == "HAS_SUBSKILL"}
    crit_of = {n["id"]: n["criterion"] for n in nodes if n["label"] == "BandDescriptor"}
    for r in rels:
        if r["type"] == "REQUIRES":
            assert (crit_of[r["from_id"]], r["to_id"]) in has_sub, f"{r['to_id']} not a SubSkill of {r['from_id']}"
    for res in resources:
        assert res.kind in KINDS and 4 <= res.bands[0] <= res.bands[1] <= 8, res.id
        assert res.id.startswith("RES_") and "," not in res.name_vi + res.name_en, res.id
        assert res.teaches or res.practices or res.fixes or res.targets or res.topics, f"{res.id} has no target"
        assert 3 <= len(res.questions) <= 10, f"{res.id}: {len(res.questions)} questions"
        if res.kind == "lesson":
            assert res.teaches and res.passage, f"{res.id}: a lesson teaches a SubSkill and has a text"


# ------------------------------------------------------------------------------------------------- SQL migration
def q(s):
    return "NULL" if s is None else "'" + str(s).replace("'", "''") + "'"


def sub_id(*parts):
    return str(uuid.uuid5(NAMESPACE, "/".join(parts)))


READ_ALOUD_LABEL = "Đọc to"


def read_aloud_items(r):
    """Sentences the learner reads aloud and records (POST /api/exercises/{id}/read-aloud): the numbered paragraphs
    of a pronunciation drill, or the "Đọc to" paragraph of a pronunciation lesson."""
    labelled = [p for p in r.passage[1] if isinstance(p, tuple)]
    if r.id.startswith("RES_P_"):
        return [{"id": label, "text": text} for label, text in labelled if label.isdigit()]
    return [{"id": str(i), "text": text}
            for i, (label, text) in enumerate((p for p in labelled if p[0] == READ_ALOUD_LABEL), 1)]


def build_sql(resources):
    ex_rows, group_rows, question_rows, option_rows, topic_rows = [], [], [], [], []
    for i, r in enumerate(resources, 1):
        ex = exercise_id(r.id)
        content = None
        if r.passage:
            title, paragraphs = r.passage
            content = {"passageTitle": title, "paragraphs": [
                {"label": p[0], "text": p[1]} if isinstance(p, tuple) else {"text": p} for p in paragraphs]}
            read_aloud = read_aloud_items(r)
            if read_aloud:
                content["readAloud"] = read_aloud
        ex_rows.append(f"    ({q(ex)}, NULL, {q(r.title)}, {q(r.instruction)}, NULL, "
                       f"{q(json.dumps(content, ensure_ascii=False)) if content else 'NULL'}, 'PRACTICE', 'READING', "
                       f"900, 99, 0, {300 + i})")
        # consecutive questions of the same type form one group, as in the V13 drills
        groups = []
        for n, question in enumerate(r.questions, 1):
            if not groups or groups[-1][0] != question.type:
                groups.append((question.type, []))
            groups[-1][1].append((n, question))
        for g, (qtype, items) in enumerate(groups, 1):
            gid = sub_id(ex, f"g{g}")
            first, last = items[0][0], items[-1][0]
            label = f"Question {first}" if first == last else f"Questions {first}-{last}"
            letters = "ABCD"[:max(len(x.options) for _, x in items)]
            instruction = GROUP_INSTRUCTION[qtype].format(letters=", ".join(letters[:-1]) + " or " + letters[-1])
            group_rows.append(f"    ({q(gid)}, {q(ex)}, {q(label)}, {q(instruction)}, NULL, NULL, {q(qtype)}, "
                              f"{q(f'{first}-{last}')}, {len(items)}, {g})")
            for n, question in items:
                qid = sub_id(ex, f"q{n}")
                question_rows.append(f"    ({q(qid)}, {q(ex)}, {q(gid)}, {q(question.text)}, {q(qtype)}, NULL, NULL, "
                                     f"NULL, {q(question.why)}, 1, {n})")
                for k, text in enumerate(question.options):
                    correct = question.answer == k if qtype == "MULTIPLE_CHOICE" else True
                    shown = f"{'ABCD'[k]}. {text}" if qtype == "MULTIPLE_CHOICE" else text
                    option_rows.append(f"    ({q(sub_id(qid, f'o{k}'))}, {q(qid)}, {q(shown)}, "
                                       f"{'TRUE' if correct else 'FALSE'}, {1 if correct else 0}, NULL, {k + 1})")
    for ex, topic in sorted(onto.EXERCISE_TOPICS.items()):
        topic_rows.append(f"UPDATE exercises SET content = COALESCE(content, '{{}}'::jsonb) || "
                          f"jsonb_build_object('topic', {q(topic)}) WHERE id = {q(ex)};")

    header = [
        "-- ============================================================",
        "-- IELTS Graph - KG v1 practice resources",
        "-- Migration: V24__seed_kg_v1_resources.sql",
        f"-- {len(resources)} exercises, one per KG v1 Resource (kg/data/nodes.csv, sql_ref = 'exercises:<id>'):",
        "-- lessons, drills, band 7-8 stretch tasks, model answers, strategies and topic vocabulary.",
        "-- skill_type is READING on purpose, as in V13: the objective runner and auto-grading only accept",
        "-- READING/LISTENING; the Writing/Speaking relation lives in the KG.",
        "-- Also tags the existing Writing/Speaking prompts with a KG Topic (exercises.content.topic).",
        "-- GENERATED by kg/build/build_v1.py: edit the data in kg/build and regenerate, do not edit by hand.",
        "-- ============================================================",
        "",
    ]
    parts = [
        ("INSERT INTO exercises (id, lesson_id, title, instruction, audio_url, content, exercise_type, skill_type, "
         "time_limit, max_attempts, passing_score, ordering)", ex_rows),
        ("INSERT INTO question_groups (id, exercise_id, group_title, group_instruction, passage_reference, image_url, "
         "question_type, question_range, correct_answer_count, ordering)", group_rows),
        ("INSERT INTO questions (id, exercise_id, question_group_id, question_text, question_type, image_url, "
         "audio_url, reading_passage, explanation, points, ordering)", question_rows),
        ("INSERT INTO question_options (id, question_id, option_text, is_correct, point, explanation, ordering)",
         option_rows),
    ]
    body = []
    for head, rows in parts:
        body += [head, "VALUES", ",\n".join(rows) + ";", ""]
    body += ["-- Topic of the existing Writing/Speaking prompts"] + topic_rows
    return "\n".join(header + body) + "\n", len(question_rows)


def check_exercise_topics():
    text = "".join(p.read_text(encoding="utf-8") for p in MIGRATIONS.glob("V*.sql") if p != SQL_OUT)
    missing = [e for e in onto.EXERCISE_TOPICS if f"'{e}'" not in text]
    assert not missing, f"exercise ids not found in the migrations: {missing}"
    topics = {t[0] for t in onto.TOPICS}
    assert set(onto.EXERCISE_TOPICS.values()) <= topics


def main():
    v0_nodes = [r for r in read_csv(NODES) if r["version"] == "v0"]
    v0_rels = [r for r in read_csv(RELS) if r["version"] == "v0"]
    resources = load_resources()
    nodes, rels = build_kg(v0_nodes, v0_rels, resources)
    check_kg(nodes, rels, resources)
    check_exercise_topics()
    sql, n_questions = build_sql(resources)
    write_csv(NODES, NODE_FIELDS, nodes)
    write_csv(RELS, REL_FIELDS, rels)
    SQL_OUT.write_text(sql, encoding="utf-8")
    kinds = {}
    for r in resources:
        kinds[r.kind] = kinds.get(r.kind, 0) + 1
    print(f"nodes {len(nodes)} (v1 {len(nodes) - len(v0_nodes)}), relationships {len(rels)} "
          f"(v1 {len(rels) - len(v0_rels)})")
    print(f"resources {len(resources)} {kinds}, questions {n_questions}")
    print(f"wrote {NODES.relative_to(ROOT)}, {RELS.relative_to(ROOT)}, {SQL_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()

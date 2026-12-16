"""Agreement between the AI grader and human scores on the held-out split, against the constant baseline B0, the
grading time and the stability over repeated gradings. Writes metrics.csv, errors.csv, baseline.json, latency.csv
and stability.csv from results/*.jsonl and pron_speechocean.csv. Standard library only.

Rules (fixed before looking at the held-out numbers):
- Only the held-out split is graded. B0 always predicts the mean human score of the calibration split, rounded
  to 0.5; it needs no AI call.
- Writing: human = reference band of writing_v1 (4 criteria and overall). QWK on half-band classes (overall)
  or whole bands (criteria).
- Speaking: human = Speak & Improve Part 3 mark (0-6, about CEFR: 3 = B1, 4 = B2, 5 = C1). The AI band is put on the
  same scale with the CEFR comparison of Cambridge (IELTS 4.0-5.0 = B1, 5.5-6.5 = B2, 7.0-8.0 = C1), taking the
  middle of each range: mark = (band - 4.5) / 1.5 + 3. Errors are also given in IELTS-band units (x 1.5).
  QWK on 0.5-step classes of the mark scale.
- Pronunciation: speechocean762 expert scores (0-10, x 10) against the Gemini scores (0-100).
- Large error: |AI - human| >= 1 IELTS band (Writing overall, Speaking after conversion).
- Stability: items graded 3 times (results/<skill>_repeat1/2.jsonl); range of the overall band over the 3 gradings.
"""
import csv
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
CRIT_W = ["CRIT_W_TR", "CRIT_W_CC", "CRIT_W_LR", "CRIT_W_GRA"]


def load_jsonl(name):
    path = HERE / "results" / name
    return [json.loads(l) for l in open(path, encoding="utf-8")] if path.exists() else []


def mean(xs):
    return sum(xs) / len(xs) if xs else float("nan")


def ranks(xs):
    order = sorted(range(len(xs)), key=lambda i: xs[i])
    r = [0.0] * len(xs)
    i = 0
    while i < len(order):
        j = i
        while j + 1 < len(order) and xs[order[j + 1]] == xs[order[i]]:
            j += 1
        for k in range(i, j + 1):
            r[order[k]] = (i + j) / 2 + 1
        i = j + 1
    return r


def pearson(a, b):
    if len(a) < 3:
        return float("nan")
    ma, mb = mean(a), mean(b)
    sa = math.sqrt(sum((x - ma) ** 2 for x in a))
    sb = math.sqrt(sum((y - mb) ** 2 for y in b))
    return sum((x - ma) * (y - mb) for x, y in zip(a, b)) / (sa * sb) if sa and sb else float("nan")


def spearman(a, b):
    return pearson(ranks(a), ranks(b))


def qwk(a, b):
    """Quadratic weighted kappa of two lists of integer classes."""
    lo, hi = min(a + b), max(a + b)
    n = hi - lo + 1
    if n < 2:
        return float("nan")
    obs = [[0] * n for _ in range(n)]
    for x, y in zip(a, b):
        obs[x - lo][y - lo] += 1
    ha = [sum(row) for row in obs]
    hb = [sum(obs[i][j] for i in range(n)) for j in range(n)]
    total = len(a)
    num = den = 0.0
    for i in range(n):
        for j in range(n):
            w = (i - j) ** 2 / (n - 1) ** 2
            num += w * obs[i][j]
            den += w * ha[i] * hb[j] / total
    return 1 - num / den if den else float("nan")


def half(x):
    return min(9.0, max(0.0, math.floor(x * 2 + 0.5) / 2))


def stats(ai, human, classes, unit=1.0, within=0.5):
    """ai and human on the same scale; classes(x) gives the integer class for QWK; unit converts errors to bands."""
    err = [(a - h) * unit for a, h in zip(ai, human)]
    return {
        "n": len(ai),
        "mae_band": round(mean([abs(e) for e in err]), 3),
        "bias_band": round(mean(err), 3),
        "within_0.5": round(mean([abs(e) <= within + 1e-9 for e in err]), 3),
        "within_1.0": round(mean([abs(e) <= 1.0 + 1e-9 for e in err]), 3),
        "qwk": round(qwk([classes(a) for a in ai], [classes(h) for h in human]), 3),
        "spearman": round(spearman(ai, human), 3),
    }


def b0_writing():
    """B0: the mean reference band of the calibration split, rounded to 0.5 (needs no AI call)."""
    essays = json.load(open(ROOT / "data" / "writing_v1" / "essays.json", encoding="utf-8"))
    return half(mean([e["reference_bands"]["overall"] for e in essays if e["split"] == "dev"]))


def writing(rows, out, errors, b0):
    ok = [r for r in rows if r.get("ai_overall") is not None and r["split"] == "heldout"]
    human = [r["human"]["overall"] for r in ok]
    b0["writing"] = b0_writing()
    out.append({"skill": "writing", "target": "overall", "split": "heldout", "method": "B0",
                **stats([b0["writing"]] * len(ok), human, lambda x: round(x * 2))})
    out.append({"skill": "writing", "target": "overall", "split": "heldout", "method": "AI",
                **stats([r["ai_overall"] for r in ok], human, lambda x: round(x * 2))})
    for c in CRIT_W:
        pairs = [(r["ai_criteria"].get(c), r["human"][c]) for r in ok if r["ai_criteria"].get(c) is not None]
        out.append({"skill": "writing", "target": c, "split": "heldout", "method": "AI",
                    **stats([p[0] for p in pairs], [p[1] for p in pairs], round, within=0.0)})
    for r in ok:
        diff = r["ai_overall"] - r["human"]["overall"]
        if abs(diff) >= 1.0:
            worst = max(CRIT_W, key=lambda c: abs((r["ai_criteria"].get(c) or 0) - r["human"][c]))
            errors.append({"skill": "writing", "id": r["id"], "human": r["human"]["overall"],
                           "ai": r["ai_overall"], "diff_band": diff, "kind": kind_of(diff, r["human"]["overall"]),
                           "ai_criteria": " ".join(str(r["ai_criteria"].get(c)) for c in CRIT_W),
                           "human_criteria": " ".join(str(r["human"][c]) for c in CRIT_W),
                           "largest_criterion_gap": worst, "word_count": r["word_count"], "task": r["task"],
                           "duration_sec": "", "speech_rate_wpm": "", "pronunciation": ""})


def to_mark(band):
    return (band - 4.5) / 1.5 + 3


def to_band(mark):
    return (mark - 3) * 1.5 + 4.5


def kind_of(diff, human_band):
    if diff < 0:
        return "under-scored, high band" if human_band >= 7 else "under-scored"
    return "over-scored, low band" if human_band <= 5 else "over-scored"


def b0_speaking():
    """B0: the mean IELTS band equivalent of the calibration split marks, rounded to 0.5 (needs no AI call)."""
    rows = list(csv.DictReader(open(HERE / "speaking_sample.csv", encoding="utf-8")))
    return half(mean([to_band(float(r["human_p3"])) for r in rows if r["split"] == "calibration"]))


def speaking(rows, out, errors, b0):
    ok = [r for r in rows if r.get("ai_overall") is not None and r["split"] == "heldout"]
    human = [r["human_p3"] for r in ok]
    classes = lambda m: round(m * 2)
    b0["speaking"] = b0_speaking()
    out.append({"skill": "speaking", "target": "overall vs P3 mark", "split": "heldout", "method": "B0",
                **stats([to_mark(b0["speaking"])] * len(ok), human, classes, unit=1.5, within=0.5)})
    out.append({"skill": "speaking", "target": "overall vs P3 mark", "split": "heldout", "method": "AI",
                **stats([to_mark(r["ai_overall"]) for r in ok], human, classes, unit=1.5, within=0.5)})
    for c in ("CRIT_S_FC", "CRIT_S_LR", "CRIT_S_GRA", "CRIT_S_P"):
        pairs = [(r["ai_criteria"].get(c), h) for r, h in zip(ok, human) if r["ai_criteria"].get(c) is not None]
        out.append({"skill": "speaking", "target": f"{c} vs P3 mark (rank only)", "split": "heldout",
                    "method": "AI", "n": len(pairs),
                    "spearman": round(spearman([p[0] for p in pairs], [p[1] for p in pairs]), 3)})
    for k in ("accuracy", "fluency", "prosody"):
        pairs = [((r.get("pronunciation") or {}).get(k), r["human_p3"]) for r in ok]
        pairs = [p for p in pairs if p[0] is not None]
        out.append({"skill": "speaking", "target": f"pronunciation {k} vs P3 mark (rank only)", "split": "heldout",
                    "method": "AI", "n": len(pairs),
                    "spearman": round(spearman([p[0] for p in pairs], [p[1] for p in pairs]), 3)})
    for r in ok:
        diff = r["ai_overall"] - to_band(r["human_p3"])
        if abs(diff) >= 1.0:
            worst = max(("CRIT_S_FC", "CRIT_S_LR", "CRIT_S_GRA", "CRIT_S_P"),
                        key=lambda c: abs((r["ai_criteria"].get(c) or 0) - to_band(r["human_p3"])))
            p = r.get("pronunciation") or {}
            errors.append({"skill": "speaking", "id": r["id"],
                           "human": round(to_band(r["human_p3"]), 2), "ai": r["ai_overall"], "diff_band": round(diff, 2),
                           "kind": kind_of(diff, to_band(r["human_p3"])),
                           "ai_criteria": " ".join(str(r["ai_criteria"].get(c))
                                                   for c in ("CRIT_S_FC", "CRIT_S_LR", "CRIT_S_GRA", "CRIT_S_P")),
                           "human_criteria": "", "largest_criterion_gap": worst,
                           "word_count": r.get("word_count"), "task": "S&I P3",
                           "duration_sec": r.get("duration_sec"), "speech_rate_wpm": r.get("speech_rate_wpm"),
                           "pronunciation": "/".join(str(p.get(k, "")) for k in ("accuracy", "fluency", "prosody"))
                           if p else ""})


def pron(out):
    path = HERE / "pron_speechocean.csv"
    if not path.exists():
        return
    rows = [r for r in csv.DictReader(open(path, encoding="utf-8")) if r["ai_accuracy"] != ""]
    for ai_key, human_key in (("ai_accuracy", "human_accuracy"), ("ai_fluency", "human_fluency"),
                              ("ai_prosody", "human_prosodic")):
        pairs = [(float(r[ai_key]), float(r[human_key]) * 10) for r in rows if r[ai_key] != ""]
        ai, human = [p[0] for p in pairs], [p[1] for p in pairs]
        out.append({"skill": "pronunciation", "target": f"{ai_key} vs expert {human_key} (0-100)",
                    "split": "heldout", "method": "AI", "n": len(pairs),
                    "mae_band": round(mean([abs(a - h) for a, h in pairs]), 2),
                    "bias_band": round(mean([a - h for a, h in pairs]), 2),
                    "spearman": round(spearman(ai, human), 3), "pearson": round(pearson(ai, human), 3)})


def percentile(xs, q):
    xs = sorted(xs)
    k = (len(xs) - 1) * q
    lo, hi = int(k), min(int(k) + 1, len(xs) - 1)
    return round(xs[lo] + (xs[hi] - xs[lo]) * (k - lo))


def latency(runs):
    """Grading time per answer as the backend stores it (aiLatencyMs: from the start of grading, queue wait not
    included), and the time from submit to GRADED as the client sees it (end_to_end_ms), for graded answers."""
    with open(HERE / "latency.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["skill", "prompt_version", "answers", "graded", "retried", "median_ms", "p90_ms", "max_ms",
                    "end_to_end_median_ms", "end_to_end_max_ms"])
        for skill, rows in runs:
            ok = [r for r in rows if r.get("http") == 200]
            ms = [r["latency_ms"] for r in ok if r.get("latency_ms") is not None]
            e2e = [r["end_to_end_ms"] for r in ok if r.get("end_to_end_ms") is not None]
            retried = sum(1 for r in ok if (r.get("grading_attempts") or 1) > 1)
            versions = " ".join(sorted({r.get("prompt_version") or "" for r in ok}))
            w.writerow([skill, versions, len(rows), len(ok), retried]
                       + ([percentile(ms, 0.5), percentile(ms, 0.9), max(ms)] if ms else ["", "", ""])
                       + ([percentile(e2e, 0.5), max(e2e)] if e2e else ["", ""]))


def stability():
    """Repeat grading: the items of results/<skill>_repeat1.jsonl and _repeat2.jsonl, with their first grading in
    results/<skill>.jsonl, so 3 gradings of the same answer by the same system."""
    rows = []
    for skill in ("writing", "speaking"):
        runs = [{r["id"]: r for r in load_jsonl(f"{skill}{sfx}.jsonl") if r.get("ai_overall") is not None}
                for sfx in ("", "_repeat1", "_repeat2")]
        crit = CRIT_W if skill == "writing" else ["CRIT_S_FC", "CRIT_S_LR", "CRIT_S_GRA", "CRIT_S_P"]
        for item_id in sorted(set(runs[1]) & set(runs[2]) & set(runs[0])):
            bands = [run[item_id]["ai_overall"] for run in runs]
            crit_ranges = [max(run[item_id]["ai_criteria"].get(c) or 0 for run in runs)
                           - min(run[item_id]["ai_criteria"].get(c) or 0 for run in runs) for c in crit]
            rows.append({"skill": skill, "id": item_id, "overall_1": bands[0], "overall_2": bands[1],
                         "overall_3": bands[2], "overall_range": max(bands) - min(bands),
                         "criteria_same": sum(1 for x in crit_ranges if x == 0), "criteria_max_range": max(crit_ranges)})
    with open(HERE / "stability.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0]) if rows else ["skill", "id"])
        w.writeheader()
        w.writerows(rows)
    return rows


def main():
    out, errors, b0 = [], [], {}
    writing(load_jsonl("writing.jsonl"), out, errors, b0)
    sp = load_jsonl("speaking.jsonl")
    if sp:
        speaking(sp, out, errors, b0)
    pron(out)
    fields = ["skill", "target", "split", "method", "n", "mae_band", "bias_band", "within_0.5", "within_1.0",
              "qwk", "spearman", "pearson"]
    with open(HERE / "metrics.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        w.writerows(out)
    with open(HERE / "errors.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=list(errors[0]) if errors else ["id"])
        w.writeheader()
        w.writerows(errors)
    (HERE / "baseline.json").write_text(json.dumps(b0, indent=2) + "\n", encoding="utf-8")
    latency([("writing", load_jsonl("writing.jsonl")), ("speaking", sp)])
    stab = stability()
    for r in out:
        print({k: v for k, v in r.items() if v not in ("", None)})
    print(len(errors), "large errors;", len(stab), "repeated items")


if __name__ == "__main__":
    main()

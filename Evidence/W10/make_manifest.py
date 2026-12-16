"""Writes manifest.json: sha256 of every evidence file and of the input data, git commit, settings, date.
Run it last, after the other files have been produced."""
import hashlib
import json
import subprocess
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
DATA = [
    "data/writing_v1/essays.json",
    "Evidence/W10/speaking_sample.csv",
    "ai/prompts/writing_v1.system.txt",
    "ai/prompts/writing_features_v1.system.txt",
    "ai/prompts/speaking_v1.system.txt",
    "ai/rubric/writing_rubric.json",
    "ai/rubric/speaking_rubric.json",
    "data/learner_sim/interaction_logs.csv",
    "data/learner_sim/true_mastery.csv",
    "data/learner_sim/targets.csv",
    "data/learner_sim/attempt_bands.csv",
    "data/learner_sim/attempt_bands_noise1.csv",
    "kg/data/relationships.csv",
]
SETTINGS = {
    "issue": "W10: agreement of the AI grader with human scores, grading time, and the recommendation ranking, on the "
             "current system",
    "writing": "writing_v1, 40 essays: dev (16) = calibration (only its reference bands, for B0), test (24) = "
               "held-out, graded once; reference bands of the source (automated scorer of writing9.com, 4 criteria and "
               "overall); grader as in the repo: features prompt + fixed band rules (rules-v1) + feedback prompt "
               "writing-v3.0, gemini-3.8-flash",
    "speaking": "30 Speak & Improve 2025 dev Part 3 answers (select_speaking.py, seed 9: 8 calibration for B0, 22 "
                "held-out graded once), graded as QT_S_PART3; Whisper small, pronunciation by Gemini "
                "(gemini-3.5-flash-lite), grader prompt speaking-v1.4 with gemini-3.8-flash",
    "speaking_scale": "human mark 0-6 (3 = B1, 4 = B2, 5 = C1) vs AI band through mark = (band - 4.5) / 1.5 + 3",
    "baseline": "B0 = mean human score of the calibration split rounded to 0.5 (baseline.json)",
    "stability": "6 Writing + 6 Speaking held-out items spread over the score range, graded twice more "
                 "(results/*_repeat1.jsonl, *_repeat2.jsonl, stability.csv)",
    "pronunciation": "speechocean762 test, 49 adult sentences stratified by expert total score (seed 9), scored by the "
                     "pronunciation scorer of the repo (gemini-3.5-flash-lite, no reference text) against 5 experts",
    "latency": "aiLatencyMs stored by the backend per graded answer, from the start of grading (queue wait not "
               "included); end_to_end_ms = submit to GRADED as the client sees it (latency.csv)",
    "grading": "asynchronous: submit returns 202, the client polls the submission until GRADED or FAILED; the "
               "queue grades at most 3 answers at a time and retries a failed grading up to 3 attempts",
    "caveat": "the held-out items were looked at while the grading prompts were developed, so they are not fully "
              "unseen; LLM scores can differ a little between runs",
    "recommendation": "RecommendationOfflineEvaluationTest, scenarios current (band noise 0.5) and current_noise_1 "
                      "(band noise 1.0): 60 synthetic learners, 8 weeks, profile rules the system runs now (drills "
                      "create no event, CLEAN weight 0.5, BAND events for TR/TA/CC/FC); G vs B2 paired bootstrap 2000, "
                      "seed 20261108 (recommendation_metrics.csv, recommendation_comparison.csv)",
    "not_in_git": "corpus audio, essays text and transcripts (licences), only ids and scores are kept",
}


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True, check=True).stdout.strip()


def main():
    files = sorted(p for p in HERE.rglob("*") if p.is_file() and p.name != "manifest.json"
                   and "__pycache__" not in p.parts)
    manifest = {
        "issue": SETTINGS["issue"],
        "generated_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "git_commit": git("rev-parse", "HEAD"),
        "git_dirty": bool(git("status", "--porcelain", "--", "backend", "frontend", "kg", "ai", "data")),
        "settings": SETTINGS,
        "data": [{"path": p, "sha256": sha256(ROOT / p)} for p in DATA],
        "files": [{"path": p.relative_to(ROOT).as_posix(), "sha256": sha256(p)} for p in files],
    }
    (HERE / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote manifest.json ({len(files)} files, commit {manifest['git_commit'][:7]})")


if __name__ == "__main__":
    main()

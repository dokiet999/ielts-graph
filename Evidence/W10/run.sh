#!/usr/bin/env bash
# Measures the agreement of the AI grader with human scores, and the grading time. Run from anywhere:
#   bash Evidence/W10/run.sh
#
# Needs: Postgres with an EMPTY database (the backend creates the schema on start), Neo4j with the KG, the ASR
# service (ai/asr_service, PRON_ENABLED=true), the backend started with HTTP_BASIC_ENABLED=true, a Gemini key in
# GEMINI_API_KEY (environment only, never in a file), ffmpeg, the local data/writing_v1/essays.json (not in Git) and:
#   SANDI_DIR   Speak & Improve Corpus 2025 (registration with Cambridge), with data/flac/dev/01 unpacked
#   SO762       speechocean762 test parquet (Hugging Face mispeech/speechocean762)
#   WAV_DIR     scratch folder for the converted audio (not in the repo)
#   PSQL        command that runs psql on the empty database, e.g. "docker exec -i <container> psql -U <user> -d <db>"
#   BASE        backend URL (default http://localhost:8081)
# Real LLM calls: the AI scores can differ a little between runs.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
PYTHON="${PYTHON:-python}"
BASE="${BASE:-http://localhost:8081}"
cd "$HERE"

# 1. Speaking sample (fixed seed) and the exercises that carry the prompts of both sets
"$PYTHON" select_speaking.py
PYTHONIOENCODING=utf-8 "$PYTHON" run_eval.py sql > eval_exercises.sql
$PSQL -q < eval_exercises.sql

# 2. Grade the held-out split through the system (submit, then wait for the grading queue; a rerun retries only
#    the failed items), then grade 6 + 6 items (spread over the score range) twice more for the stability check
W_REPEAT=w2_001,w2_010,w2_016,w2_025,w2_032,w2_038
S_REPEAT=SI114J-00752-P30017,SI127E-00934-P30017,SI127E-01399-P30017,SI127E-01826-P30017,SI1267-00862-P30017,SI12BD-00535-P30017
"$PYTHON" run_eval.py writing --base "$BASE" --heldout-only
"$PYTHON" run_eval.py speaking --base "$BASE" --heldout-only
for n in 1 2; do
  "$PYTHON" run_eval.py writing --base "$BASE" --ids "$W_REPEAT" --out-suffix "_repeat$n"
  "$PYTHON" run_eval.py speaking --base "$BASE" --ids "$S_REPEAT" --out-suffix "_repeat$n"
done

# 3. Recommendation (weak SubSkill ranking) on the synthetic learners, with the profile rules the system runs now
#    (Java 21; no database, no Neo4j, no Gemini). Also rewrites Evidence/W07 with the same values as before.
(cd ../../backend/ielts-backend/ielts-backend && ./mvnw -q test -Dtest=RecommendationOfflineEvaluationTest -Dsim.write=true)

# 4. Pronunciation against experts (scorer called directly, same code as the ASR service)
"$PYTHON" eval_pron_speechocean.py --parquet "$SO762"

# 5. Metrics against B0, latency, stability, figure, then the manifest (last, because it hashes the other files)
"$PYTHON" analyze.py
"$PYTHON" make_figures.py
"$PYTHON" make_manifest.py

#!/usr/bin/env bash
# Runs the chatbot test of Evidence/W11 on a running system. Run from anywhere:  bash Evidence/W11/run.sh
#
# Needs: Postgres with the seed data (student_profile of V19, admin_demo), Neo4j with the KG (bash kg/load/load.sh),
# the backend with GEMINI_API_KEY in its environment (never in a file), and Python with matplotlib.
#   BASE       backend URL (default http://localhost:8081)
#   REINDEX=1  rebuild the chatbot knowledge base first (needed once on a new Neo4j)
# Answers come from a real LLM: they differ a little between runs.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
PYTHON="${PYTHON:-python}"
BASE="${BASE:-http://localhost:8081}"

cd "$HERE"
if [ "${REINDEX:-0}" = "1" ]; then
  "$PYTHON" run_chat_eval.py --base "$BASE" --reindex
else
  "$PYTHON" run_chat_eval.py --base "$BASE"
fi
"$PYTHON" make_figures.py

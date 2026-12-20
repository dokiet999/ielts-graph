"""Runs the chatbot test questions (cases.json) against a running system and scores every answer.

Needs the stack up: backend, Postgres with the seed data (V19 student_profile), Neo4j with the KG and the chatbot
knowledge base indexed (POST /api/admin/chat/reindex, or --reindex here), and GEMINI_API_KEY on the backend.
Real requests and real Gemini calls. Standard library only.

    python run_chat_eval.py --base http://localhost:8081 [--reindex] [--only K1,M2]

Writes results/answers.jsonl (full answer of every question), results.csv (one row per question and its automatic
checks) and, once, human_scores.csv (empty columns to score the answers by hand). make_figures.py turns them into
tables and a figure.
"""
import argparse
import csv
import json
import re
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
PASSWORD = "Demo@123"
FRESH_PASSWORD = "Eval@12345"
ADMIN = "admin_demo"
NO_MATERIAL = ["chua co tai lieu", "khong co tai lieu", "chua co thong tin", "khong co thong tin", "chua co du lieu"]
CHECKS = ["ok", "intent", "retrieval", "citation", "practice", "grounded", "vietnamese"]


def fold(text):
    """Lower case without Vietnamese accents, like the backend IntentRouter."""
    text = unicodedata.normalize("NFD", text or "")
    text = "".join(c for c in text if unicodedata.category(c) != "Mn")
    return text.replace("đ", "d").replace("Đ", "D").lower()


class Api:
    def __init__(self, base):
        self.base = base.rstrip("/")

    def call(self, method, path, body=None, token=None, timeout=150):
        req = urllib.request.Request(self.base + path, method=method,
                                     data=None if body is None else json.dumps(body).encode())
        req.add_header("Content-Type", "application/json")
        if token:
            req.add_header("Authorization", "Bearer " + token)
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return r.status, json.loads(r.read() or b"{}"), dict(r.headers)
        except urllib.error.HTTPError as e:
            raw = e.read()
            try:
                payload = json.loads(raw)
            except ValueError:
                payload = {"raw": raw.decode("utf-8", "replace")}
            return e.code, payload, dict(e.headers)
        except (urllib.error.URLError, TimeoutError) as e:
            return 0, {"error": str(e)}, {}

    def login(self, username, password=PASSWORD):
        status, payload, _ = self.call("POST", "/api/auth/login", {"username": username, "password": password})
        if status != 200:
            raise SystemExit(f"Login {username} failed ({status}): {payload}")
        return payload["data"]["accessToken"]

    def register(self, username):
        status, payload, _ = self.call("POST", "/api/auth/register", {
            "username": username, "password": FRESH_PASSWORD, "fullName": "Chat eval " + username,
            "email": f"{username}@example.test", "role": "STUDENT"})
        if status not in (200, 201):
            raise SystemExit(f"Register {username} failed ({status}): {payload}")
        return payload["data"]["accessToken"]


def send(api, token, conversation_id, text):
    """One message; a busy model (502/503) or the rate limit (429) is waited for, as a learner would retry."""
    attempts = 0
    while True:
        attempts += 1
        start = time.perf_counter()
        status, payload, headers = api.call("POST", f"/api/chat/conversations/{conversation_id}/messages",
                                            {"text": text}, token)
        seconds = time.perf_counter() - start
        if status == 429 and attempts <= 3:
            wait = int(headers.get("Retry-After", "60"))
            print(f"    rate limited, waiting {wait} s")
            time.sleep(wait + 1)
            continue
        if status in (502, 503) and attempts <= 2:
            print(f"    {status} {payload.get('code')}, retrying in 20 s")
            time.sleep(20)
            continue
        return status, payload, seconds, attempts


def score(case, status, answer, hits):
    """The automatic checks of one answer: True, False, or None when the check does not apply."""
    e = case["expect"]
    content = answer.get("content") or ""
    text = fold(content)
    citations = answer.get("citations") or []
    resources = answer.get("resources") or []
    cited = {c.get("sourceId") for c in citations}
    r = {c: None for c in CHECKS}
    r["ok"] = status == 200
    if not r["ok"]:
        return r
    if e.get("intent"):
        r["intent"] = answer.get("intent") in e["intent"]
    if e.get("sources") and hits is not None:
        r["retrieval"] = any(h.get("sourceId") in e["sources"] for h in hits)
    if e.get("sources") or e.get("sourceTypes"):
        r["citation"] = bool(cited & set(e.get("sources", []))) or any(
            c.get("sourceType") in e.get("sourceTypes", []) for c in citations)
    elif e.get("noCitations") or e.get("noMaterial"):
        r["citation"] = not citations if e.get("noCitations") else None
    if e.get("practice") == "required":
        allowed = set(e.get("practiceErrors", []))
        r["practice"] = bool(resources) and all(
            not allowed or p.get("errorType") is None or p.get("errorType") in allowed for p in resources)
    elif e.get("practice") == "forbidden":
        r["practice"] = not resources
    grounded = []
    if e.get("mentionsAny"):
        grounded.append(any(fold(k) in text for k in e["mentionsAny"]))
    if e.get("mentionsAll"):
        grounded.append(all(fold(k) in text for k in e["mentionsAll"]))
    if e.get("mentionsAnyErrors"):
        grounded.append(any(fold(k) in text for k in e["mentionsAnyErrors"]))
    if e.get("mustNotMatch"):
        grounded.append(not any(re.search(p, text) for p in e["mustNotMatch"]))
    if e.get("noMaterial"):
        grounded.append(any(p in text for p in NO_MATERIAL))
    if e.get("maxEnglishWords"):
        english = [w for w in re.findall(r"[A-Za-z']+", content) if w.isascii() and len(w) > 1]
        grounded.append(len(english) <= e["maxEnglishWords"])
    if grounded:
        r["grounded"] = all(grounded)
    r["vietnamese"] = text != content.lower() or not content  # has accents
    return r


def row(r):
    """One line of results.csv from one record of answers.jsonl (the check columns keep the check names)."""
    answer = r["answer"]
    return {
        "id": r["id"], "group": r["group"], "question": r["question"],
        "http": r["status"], "answer_intent": answer.get("intent") or (r.get("error") or ""),
        "seconds": f"{r['seconds']:.2f}", "attempts": r["attempts"],
        "cited_sources": " ".join(dict.fromkeys(c.get("sourceId") or "" for c in answer.get("citations") or [])),
        "suggested_practice": " ".join(p.get("resourceId") or "" for p in answer.get("resources") or []),
        **{c: "" if r["checks"][c] is None else int(r["checks"][c]) for c in CHECKS},
        "auto_pass": int(r["pass"]),
        "answer": (answer.get("content") or "").replace("\n", " ")[:600],
    }


def write_results(out):
    with open(HERE / "results.csv", "w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(row(out[0])))
        w.writeheader()
        w.writerows(row(r) for r in out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--rewrite-csv", action="store_true",
                    help="only rebuild results.csv from results/answers.jsonl (no request)")
    ap.add_argument("--base", default="http://localhost:8081")
    ap.add_argument("--reindex", action="store_true", help="rebuild the knowledge base first")
    ap.add_argument("--only", help="comma separated case ids")
    args = ap.parse_args()
    if args.rewrite_csv:
        lines = (HERE / "results" / "answers.jsonl").read_text(encoding="utf-8").splitlines()
        write_results([json.loads(line) for line in lines if line.strip()])
        return

    cases = json.loads((HERE / "cases.json").read_text(encoding="utf-8"))["cases"]
    if args.only:
        wanted = set(args.only.split(","))
        cases = [c for c in cases if c["id"] in wanted]
    api = Api(args.base)

    admin = api.login(ADMIN)
    if args.reindex:
        print("Reindexing the knowledge base...")
        status, payload, _ = api.call("POST", "/api/admin/chat/reindex", token=admin, timeout=1800)
        print(f"  {status}: {payload.get('data')}")
    status, payload, _ = api.call("GET", "/api/admin/chat/search?q=article&k=1", token=admin)
    if status != 200 or not payload.get("data"):
        raise SystemExit(f"The knowledge base is empty or unreachable ({status}): run with --reindex")

    # The learner profile of student_profile is built on the first visit of the personalization tab
    profile = api.login("student_profile")
    api.call("GET", "/api/personalization", token=profile, timeout=120)

    run_id = time.strftime("%m%d%H%M%S")
    conversations = {}
    rows, out = [], []
    for case in cases:
        print(f"{case['id']}: {case['question'][:70]}")
        if case["account"] == "fresh":
            token = api.register(f"eval_{run_id}_{case['id'].lower()}")
        else:
            token = profile
        ctx = case["context"]
        key = (case["account"] if case["account"] != "fresh" else case["id"], ctx["type"], ctx.get("id"))
        if key not in conversations:
            status, payload, _ = api.call("POST", "/api/chat/conversations",
                                          {"contextType": ctx["type"], "contextId": ctx.get("id")}, token)
            if status != 200:
                raise SystemExit(f"  cannot open the conversation ({status}): {payload}")
            conversations[key] = payload["data"]["id"]

        hits = None
        if case["expect"].get("sources"):
            q = urllib.parse.quote(case["question"][:500])
            s, p, _ = api.call("GET", f"/api/admin/chat/search?q={q}&k=5", token=admin)
            hits = p.get("data") if s == 200 else None

        status, payload, seconds, attempts = send(api, token, conversations[key], case["question"])
        answer = (payload.get("data") or {}).get("assistantMessage") or {}
        checks = score(case, status, answer, hits)
        applicable = [v for v in checks.values() if v is not None]
        passed = all(applicable)
        print(f"  {status} {answer.get('intent')} {seconds:.1f} s  {'PASS' if passed else 'FAIL'} "
              + " ".join(f"{k}={'-' if v is None else int(v)}" for k, v in checks.items()))

        out.append({"id": case["id"], "group": case["group"], "question": case["question"], "status": status,
                    "error": None if status == 200 else payload.get("code"), "seconds": round(seconds, 2),
                    "attempts": attempts, "answer": answer, "search_top5": hits, "checks": checks, "pass": passed})
        rows.append(row(out[-1]))

    (HERE / "results").mkdir(exist_ok=True)
    with open(HERE / "results" / "answers.jsonl", "w", encoding="utf-8") as f:
        for r in out:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")
    write_results(out)
    # Human scores, filled by hand after reading the answers; never overwritten by a new run
    human = HERE / "human_scores.csv"
    if not human.exists():
        with open(human, "w", encoding="utf-8-sig", newline="") as f:
            w = csv.writer(f)
            w.writerow(["id", "question", "what_to_check", "correct_0_1", "helpful_1_5", "note"])
            for case in json.loads((HERE / "cases.json").read_text(encoding="utf-8"))["cases"]:
                w.writerow([case["id"], case["question"], case.get("manual", case.get("note", "")), "", "", ""])
    print(f"\n{sum(r['pass'] for r in out)}/{len(out)} questions pass every automatic check. "
          "Next: python make_figures.py")


if __name__ == "__main__":
    main()

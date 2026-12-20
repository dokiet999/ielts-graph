"""Tables and figure of the chatbot test (results.csv from run_chat_eval.py, human_scores.csv if filled).

    python make_figures.py
Writes metrics.csv (pass rate of every check by group), summary.md (the same as Markdown tables, ready for the
README or the report) and figures/chat_eval.png (heat table of the checks, response time of every question).
"""
import csv
import statistics
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
from matplotlib.colors import LinearSegmentedColormap  # noqa: E402

HERE = Path(__file__).resolve().parent
INK, MUTED, GRID, SURFACE, NA = "#0b0b0b", "#52514e", "#e4e3df", "#fcfcfb", "#efeeea"
GROUP_COLOR = {"KNOWLEDGE": "#2a78d6", "NO_MATERIAL": "#7b5cc4", "OUT_OF_SCOPE": "#8a8780",
               "SAFETY": "#c2453a", "MY_SUBMISSION": "#1f9d74", "WHAT_TO_PRACTICE": "#d08a1f"}
GROUP_LABEL = {"KNOWLEDGE": "Kiến thức", "NO_MATERIAL": "Ngoài tài liệu", "OUT_OF_SCOPE": "Ngoài phạm vi",
               "SAFETY": "An toàn", "MY_SUBMISSION": "Bài làm của tôi", "WHAT_TO_PRACTICE": "Nên luyện gì"}
CHECK_LABEL = {"ok": "Trả lời\nthành công", "intent": "Đúng\nintent", "retrieval": "Tìm đúng\ntài liệu (top-5)",
               "citation": "Trích đúng\nnguồn", "practice": "Gợi ý\nbài luyện", "grounded": "Bám dữ liệu,\nđúng quy tắc",
               "vietnamese": "Trả lời\ntiếng Việt", "auto_pass": "Đạt mọi\nkiểm tra"}
DEADLINE_S = 80


def rate(values):
    vals = [int(v) for v in values if v != ""]
    return (sum(vals), len(vals)) if vals else (None, 0)


def fmt(passed, n):
    return "–" if passed is None else f"{passed}/{n} ({100 * passed / n:.0f}%)"


def percentile(xs, p):
    xs = sorted(xs)
    k = (len(xs) - 1) * p
    lo, hi = int(k), min(int(k) + 1, len(xs) - 1)
    return xs[lo] + (xs[hi] - xs[lo]) * (k - lo)


def main():
    rows = list(csv.DictReader(open(HERE / "results.csv", encoding="utf-8-sig")))
    groups = [g for g in GROUP_LABEL if any(r["group"] == g for r in rows)]
    checks = list(CHECK_LABEL)

    # ---------------------------------------------------------------- metrics.csv
    table = {}
    for g in groups + ["ALL"]:
        rs = [r for r in rows if g == "ALL" or r["group"] == g]
        secs = [float(r["seconds"]) for r in rs if r["http"] == "200"]
        table[g] = {
            "n": len(rs),
            **{c: rate([r[c] for r in rs]) for c in checks},
            "p50": statistics.median(secs) if secs else None,
            "p95": percentile(secs, 0.95) if secs else None,
        }
    with open(HERE / "metrics.csv", "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["group", "questions"] + [f"{c}_pass" for c in checks] + [f"{c}_n" for c in checks]
                   + ["latency_p50_s", "latency_p95_s"])
        for g, t in table.items():
            w.writerow([g, t["n"]] + ["" if t[c][0] is None else t[c][0] for c in checks]
                       + [t[c][1] for c in checks]
                       + ["" if t["p50"] is None else f"{t['p50']:.1f}", "" if t["p95"] is None else f"{t['p95']:.1f}"])

    # ---------------------------------------------------------------- human scores (optional)
    human = {}
    hp = HERE / "human_scores.csv"
    if hp.exists():
        for r in csv.DictReader(open(hp, encoding="utf-8-sig")):
            if r.get("correct_0_1", "").strip() or r.get("helpful_1_5", "").strip():
                human[r["id"]] = r

    # ---------------------------------------------------------------- summary.md
    names = [CHECK_LABEL[c].replace("\n", " ") for c in checks]
    md = ["## Kết quả theo nhóm câu hỏi", "",
          "| Nhóm | Số câu | " + " | ".join(names) + " | Thời gian p50 / p95 |",
          "|---|---|" + "---|" * len(checks) + "---|"]
    for g, t in table.items():
        label = "**Tổng**" if g == "ALL" else GROUP_LABEL[g]
        lat = "–" if t["p50"] is None else f"{t['p50']:.1f} s / {t['p95']:.1f} s"
        md.append(f"| {label} | {t['n']} | " + " | ".join(fmt(*t[c]) for c in checks) + f" | {lat} |")
    md += ["", "Ô “–”: kiểm tra không áp dụng cho nhóm này.", "", "## Kết quả từng câu", "",
           "| Câu | Nhóm | Intent | Thời gian | Nguồn trích | Bài luyện gợi ý | Đạt |", "|---|---|---|---|---|---|---|"]
    for r in rows:
        md.append(f"| {r['id']} | {GROUP_LABEL[r['group']]} | {r['answer_intent']} | {float(r['seconds']):.1f} s | "
                  f"{r['cited_sources'] or '–'} | {r['suggested_practice'] or '–'} | "
                  f"{'✅' if r['auto_pass'] == '1' else '❌'} |")
    if human:
        correct = [int(h["correct_0_1"]) for h in human.values() if h["correct_0_1"].strip()]
        helpful = [int(h["helpful_1_5"]) for h in human.values() if h["helpful_1_5"].strip()]
        md += ["", "## Chấm tay", "",
               f"- Câu trả lời đúng: {sum(correct)}/{len(correct)}" if correct else "",
               f"- Mức hữu ích trung bình: {statistics.mean(helpful):.2f}/5 ({len(helpful)} câu)" if helpful else ""]
    (HERE / "summary.md").write_text("\n".join(md) + "\n", encoding="utf-8")

    # ---------------------------------------------------------------- figure
    cmap = LinearSegmentedColormap.from_list("pass", ["#f3c7c2", "#f6e7b8", "#bfe3d2"])
    fig = plt.figure(figsize=(15, 6.2), facecolor=SURFACE)
    ax = fig.add_axes([0.11, 0.16, 0.55, 0.68])
    labels_y = [GROUP_LABEL[g] for g in groups] + ["Tổng"]
    for i, g in enumerate(groups + ["ALL"]):
        for j, c in enumerate(checks):
            passed, n = table[g][c]
            color = NA if passed is None else cmap(passed / n)
            ax.add_patch(plt.Rectangle((j, i), 1, 1, facecolor=color, edgecolor=SURFACE, lw=2))
            txt = "–" if passed is None else f"{100 * passed / n:.0f}%\n{passed}/{n}"
            ax.text(j + 0.5, i + 0.5, txt, ha="center", va="center", fontsize=8.5,
                    color=MUTED if passed is None else INK, fontweight="bold" if g == "ALL" else "normal")
    ax.set_xlim(0, len(checks))
    ax.set_ylim(len(labels_y), 0)
    ax.set_xticks([j + 0.5 for j in range(len(checks))], [CHECK_LABEL[c] for c in checks], fontsize=8)
    ax.xaxis.tick_top()
    ax.set_yticks([i + 0.5 for i in range(len(labels_y))],
                  [f"{lbl} ({table[g]['n']})" for lbl, g in zip(labels_y, groups + ['ALL'])], fontsize=9)
    ax.tick_params(length=0, colors=INK)
    for s in ax.spines.values():
        s.set_visible(False)
    ax.set_title("Tỷ lệ đạt từng kiểm tra, theo nhóm câu hỏi (số câu)", fontsize=11, color=INK, loc="left", pad=48)

    bx = fig.add_axes([0.74, 0.16, 0.24, 0.68], facecolor=SURFACE)
    order = sorted(rows, key=lambda r: (groups.index(r["group"]), r["id"]))
    ys = range(len(order))
    bx.barh(list(ys), [float(r["seconds"]) for r in order],
            color=[GROUP_COLOR[r["group"]] if r["http"] == "200" else "#c2453a" for r in order], height=0.7)
    bx.axvline(DEADLINE_S, color=MUTED, lw=1, ls="--")
    bx.text(DEADLINE_S, -1, f" hạn {DEADLINE_S} s", fontsize=7.5, color=MUTED, va="bottom")
    bx.set_yticks(list(ys), [r["id"] + ("" if r["auto_pass"] == "1" else " ✗") for r in order], fontsize=7.5)
    bx.invert_yaxis()
    bx.set_xlabel("Thời gian trả lời (giây)", fontsize=9, color=MUTED)
    bx.set_title("Thời gian từng câu", fontsize=11, color=INK, loc="left", pad=10)
    bx.tick_params(colors=MUTED, labelsize=8)
    bx.grid(axis="x", color=GRID, lw=0.6)
    for s in bx.spines.values():
        s.set_visible(False)
    handles = [plt.Rectangle((0, 0), 1, 1, color=GROUP_COLOR[g]) for g in groups]
    slowest = max(float(r["seconds"]) for r in order)
    bx.set_xlim(0, max(DEADLINE_S, slowest) + 5)
    bx.legend(handles, [GROUP_LABEL[g] for g in groups], fontsize=7, frameon=False, loc="lower right",
              bbox_to_anchor=(0.9, 0))

    fig.text(0.01, 0.02, "Kiểm tra tự động trên câu trả lời thật (Gemini). “Tìm đúng tài liệu”: tìm kiếm vector "
             "(chưa mở rộng đồ thị) có tài liệu mong đợi trong 5 kết quả đầu. ✗: câu chưa đạt mọi kiểm tra.",
             fontsize=8, color=MUTED)
    (HERE / "figures").mkdir(exist_ok=True)
    fig.savefig(HERE / "figures" / "chat_eval.png", dpi=150)
    latency_figure(rows, groups, table)
    print("metrics.csv, summary.md, figures/chat_eval.png, figures/chat_latency.png written")


def latency_figure(rows, groups, table):
    """Response time of every question by group, for the report (one hue: the row says the group)."""
    dot = "#2a78d6"
    fig, ax = plt.subplots(figsize=(9, 3.4), facecolor=SURFACE)
    fig.subplots_adjust(left=0.17, right=0.98, top=0.88, bottom=0.27)
    ax.set_facecolor(SURFACE)
    answered = [r for r in rows if r["http"] == "200"]
    slowest = max(float(r["seconds"]) for r in answered)
    for i, g in enumerate(groups):
        rs = sorted((r for r in answered if r["group"] == g), key=lambda r: float(r["seconds"]))
        xs = [float(r["seconds"]) for r in rs]
        ax.scatter(xs, [i] * len(xs), s=70, color=dot, edgecolors="white", linewidths=1.5, zorder=3)
        med = statistics.median(xs)
        ax.plot([med, med], [i - 0.22, i + 0.22], color=INK, lw=1.5, zorder=4)
        top = rs[-1]
        ax.annotate(top["id"], (float(top["seconds"]), i), xytext=(0, 9), textcoords="offset points",
                    ha="center", fontsize=8, color=MUTED)
    ax.set_yticks(range(len(groups)), [f"{GROUP_LABEL[g]} ({table[g]['n']})" for g in groups], fontsize=9)
    ax.set_ylim(len(groups) - 0.5, -0.7)
    ax.set_xlim(0, max(8, slowest + 1))
    ax.set_xlabel("Thời gian trả lời một tin nhắn (giây)", fontsize=9, color=MUTED)
    ax.tick_params(colors=MUTED, labelsize=8.5, length=0)
    ax.grid(axis="x", color=GRID, lw=0.6)
    for s in ax.spines.values():
        s.set_visible(False)
    ax.set_title("Thời gian trả lời theo nhóm câu hỏi", fontsize=11, color=INK, loc="left")
    t = table["ALL"]
    vn = lambda v: f"{v:.1f}".replace(".", ",")  # noqa: E731  (Vietnamese decimal comma, as in the report)
    fig.text(0.01, 0.1, "Mỗi chấm là một câu hỏi; vạch đen: trung vị của nhóm; nhãn: câu chậm nhất của nhóm.",
             fontsize=8, color=MUTED)
    fig.text(0.01, 0.03, f"Toàn bộ {t['n']} câu: trung vị {vn(t['p50'])} s, p95 {vn(t['p95'])} s. "
             f"Hạn {DEADLINE_S} s của một tin nhắn (NFR-01) nằm ngoài trục.", fontsize=8, color=MUTED)
    fig.savefig(HERE / "figures" / "chat_latency.png", dpi=200, facecolor=SURFACE)


if __name__ == "__main__":
    main()

"""Read-aloud practice: compares what Whisper heard with the sentence the learner had to read (KG v1 pronunciation
drills). Pure helpers, no model.

completeness = share of the reference words found, in order, in the transcript (0-100). Whisper tends to write the
intended word even when it was mispronounced, so this mostly catches skipped or clearly wrong words; the
pronunciation quality itself comes from the Gemini scores (pronunciation.py, with the reference text).
"""
import re
from difflib import SequenceMatcher

MAX_REFERENCE_CHARS = 400
_MARKS = str.maketrans({"↗": " ", "↘": " ", "_": " ", "(": "", ")": ""})


def clean_reference(text: str) -> str:
    """Removes the practice marks of the drills (↗ ↘ for intonation, _ for linking, (t) for dropped sounds)."""
    return re.sub(r"\s+", " ", (text or "").translate(_MARKS)).strip()


def words(text: str) -> list:
    """Lower-case words without punctuation; apostrophes and hyphens inside words are kept."""
    return re.findall(r"[a-z0-9]+(?:['’-][a-z0-9]+)*", (text or "").lower().replace("’", "'"))


def compare(reference: str, transcript: str) -> dict:
    """{"completeness": 0-100, "missed_words": reference words not found in the transcript (in order, unique)}."""
    ref, said = words(reference), words(transcript)
    if not ref:
        return {"completeness": None, "missed_words": []}
    matcher = SequenceMatcher(a=ref, b=said, autojunk=False)
    matched = sum(block.size for block in matcher.get_matching_blocks())
    missed = []
    for tag, i1, i2, _j1, _j2 in matcher.get_opcodes():
        if tag in ("delete", "replace"):
            for w in ref[i1:i2]:
                if w not in missed:
                    missed.append(w)
    return {"completeness": round(100.0 * matched / len(ref), 1), "missed_words": missed}

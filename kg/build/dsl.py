"""Small helpers to write the KG v1 practice Resources as data (used by the files in content/)."""
from dataclasses import dataclass, field

KINDS = ("lesson", "drill", "model", "stretch", "strategy")


@dataclass
class Question:
    type: str           # MULTIPLE_CHOICE or FILL_BLANK
    text: str
    options: list       # choice: option texts; fill blank: accepted answers
    answer: int | None  # index of the correct option (choice only)
    why: str            # explanation shown after submitting (Vietnamese)


def mc(text, options, answer, why):
    """Multiple choice; `answer` is the 0-based index of the correct option."""
    assert 0 <= answer < len(options) <= 4, text
    return Question("MULTIPLE_CHOICE", text, list(options), answer, why)


def fb(text, answers, why):
    """Fill in the blank; every string in `answers` is an accepted answer."""
    answers = [answers] if isinstance(answers, str) else list(answers)
    assert answers and "______" in text, text
    return Question("FILL_BLANK", text, answers, None, why)


@dataclass
class Resource:
    id: str
    kind: str
    name_vi: str
    name_en: str
    bands: tuple                      # (min, max), whole bands 4-8
    title: str                        # exercise title (English, like the V13 drills)
    instruction: str
    questions: list
    passage: tuple | None = None      # (title, [paragraph, ...]); a paragraph is a str or (label, text)
    teaches: list = field(default_factory=list)    # TEACHES SubSkill (lesson)
    practices: list = field(default_factory=list)  # PRACTICES SubSkill
    fixes: list = field(default_factory=list)      # FIXES ErrorType
    targets: list = field(default_factory=list)    # TARGETS QuestionType
    topics: list = field(default_factory=list)     # ABOUT Topic


def res(id, kind, name_vi, name_en, bands, title, instruction, questions, passage=None, **links):
    assert kind in KINDS, id
    return Resource(id, kind, name_vi, name_en, tuple(bands), title, instruction, list(questions), passage, **links)

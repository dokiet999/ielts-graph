"""Unit tests for Praat/NumPy acoustic pronunciation scoring and /transcribe-turn."""
import io
import json
import unittest
import wave
from pathlib import Path
from types import SimpleNamespace

import numpy as np
from fastapi.testclient import TestClient
from jsonschema import Draft202012Validator

import app as service
from acoustic_pronunciation import compute_acoustic_assessment, extract_prosody_metrics
from pronunciation import PronConfig, PronunciationScorer, STATUS_ENABLED

SCHEMA = json.loads((Path(__file__).parents[1] / "schema" / "speaking_asr.schema.json").read_text(encoding="utf-8"))
VALIDATOR = Draft202012Validator(SCHEMA)
SR = 16000


def to_wav_bytes(samples: np.ndarray) -> bytes:
    pcm = (np.clip(samples, -1.0, 1.0) * 32767.0).astype("<i2")
    buf = io.BytesIO()
    with wave.open(buf, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    return buf.getvalue()


def monotone_tone(seconds: float = 2.0, freq: float = 160.0) -> np.ndarray:
    t = np.arange(int(SR * seconds)) / SR
    return (0.4 * np.sin(2 * np.pi * freq * t)).astype(np.float32)


def expressive_tone(seconds: float = 2.0) -> np.ndarray:
    t = np.arange(int(SR * seconds)) / SR
    # Pitch modulates smoothly between ~130 Hz and ~260 Hz, amplitude varies like stressed syllables
    freq_t = 190.0 + 65.0 * np.sin(2 * np.pi * 1.4 * t)
    phase = 2 * np.pi * np.cumsum(freq_t) / SR
    amp = 0.12 + 0.38 * np.abs(np.sin(2 * np.pi * 2.5 * t))
    return (amp * np.sin(phase)).astype(np.float32)


class AcousticScoringTest(unittest.TestCase):
    def test_monotone_triggers_err_monotone_and_lower_prosody_than_expressive(self):
        mono = compute_acoustic_assessment(
            monotone_tone(),
            words=[
                SimpleNamespace(word="hello", start=0.1, end=0.5, probability=0.92),
                SimpleNamespace(word="world", start=0.6, end=1.1, probability=0.90),
            ],
            duration_sec=2.0,
            transcript="hello world",
        )
        expr = compute_acoustic_assessment(
            expressive_tone(),
            words=[
                SimpleNamespace(word="hello", start=0.1, end=0.5, probability=0.92),
                SimpleNamespace(word="world", start=0.6, end=1.1, probability=0.90),
            ],
            duration_sec=2.0,
            transcript="hello world",
        )
        self.assertIsNotNone(mono)
        self.assertIsNotNone(expr)
        self.assertIn("ERR_MONOTONE", mono["acoustic_details"]["detected_errors"])
        self.assertGreater(
            expr["acoustic_details"]["f0_std_semitones"],
            mono["acoustic_details"]["f0_std_semitones"],
        )
        self.assertGreater(expr["pronunciation"]["prosody"], mono["pronunciation"]["prosody"])

    def test_low_word_probabilities_and_long_pause_trigger_kg_errors(self):
        words = [
            SimpleNamespace(word="I", start=0.0, end=0.2, probability=0.90),
            SimpleNamespace(word="literally", start=0.25, end=0.7, probability=0.41),
            SimpleNamespace(word="visited", start=2.6, end=3.0, probability=0.45),  # 1.9s pause
            SimpleNamespace(word="London.", start=3.1, end=3.6, probability=0.88),
        ]
        res = compute_acoustic_assessment(
            expressive_tone(4.0),
            words=words,
            duration_sec=4.0,
            transcript="I literally visited London.",
        )
        self.assertIsNotNone(res)
        errors = res["acoustic_details"]["detected_errors"]
        self.assertIn("ERR_MISPRONOUNCE", errors)
        self.assertIn("ERR_LONG_PAUSE", errors)
        bad_words = [w["word"] for w in res["acoustic_details"]["mispronounced_words"]]
        self.assertEqual(bad_words, ["literally", "visited"])

    def test_schema_validation_passes_for_acoustic_provider(self):
        res = compute_acoustic_assessment(
            expressive_tone(2.0),
            words=[SimpleNamespace(word="testing", start=0.1, end=0.6, probability=0.85)],
            duration_sec=2.0,
            transcript="testing",
        )
        payload = {
            "schema_version": "1.0",
            "asr_model": "whisper-small",
            "language": "en",
            "transcript": "testing",
            "features": {
                "duration_sec": 2.0,
                "word_count": 1,
                "speech_rate_wpm": 30.0,
                "pause_count": 0,
                "total_pause_sec": 0.0,
                "longest_pause_sec": 0.0,
            },
            "pronunciation": res["pronunciation"],
        }
        self.assertEqual(list(VALIDATOR.iter_errors(payload)), [])
        self.assertEqual(PronConfig.from_env({"PRON_ENABLED": "true", "PRON_PROVIDER": "acoustic"}).status(), STATUS_ENABLED)


class TranscribeTurnEndpointTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(service.app)

    def setUp(self):
        self.saved = (service.state["model"], service.pron_scorer)
        class FakeTurnWhisper:
            def transcribe(self, _samples, **_kwargs):
                words = [
                    SimpleNamespace(word=" Good", start=0.1, end=0.4, probability=0.92),
                    SimpleNamespace(word=" morning", start=0.5, end=0.9, probability=0.88),
                ]
                return [SimpleNamespace(text=" Good morning", words=words)], None

        service.state["model"] = FakeTurnWhisper()
        service.pron_scorer = PronunciationScorer(PronConfig(enabled=True, provider="acoustic"))

    def tearDown(self):
        service.state["model"], service.pron_scorer = self.saved

    def test_transcribe_turn_returns_transcript_without_scoring(self):
        r = self.client.post(
            "/transcribe-turn",
            files={"audio": ("turn.wav", to_wav_bytes(expressive_tone(1.5)), "audio/wav")},
        )
        self.assertEqual(r.status_code, 200)
        body = r.json()
        self.assertEqual(body["transcript"], "Good morning")
        self.assertIsNone(body["pronunciation"])
        self.assertIsNone(body["acoustic_details"])
        self.assertIn("processing_ms", body)


if __name__ == "__main__":
    unittest.main()

"""Unit tests of the pronunciation scoring, with Gemini and Whisper replaced by fakes (no key, no model).

Run from ai/asr_service:  python -m unittest test_pronunciation -v
"""
import base64
import io
import json
import unittest
import wave
from pathlib import Path
from types import SimpleNamespace

import httpx
import numpy as np
from jsonschema import Draft202012Validator

import pronunciation as pron
from pronunciation import (PronConfig, PronunciationError, PronunciationScorer,
                           gemini_assess, parse_final_sound_words, parse_gemini_scores, to_pcm16, to_wav)

SCHEMA = json.loads((Path(__file__).parents[1] / "schema" / "speaking_asr.schema.json").read_text(encoding="utf-8"))
VALIDATOR = Draft202012Validator(SCHEMA)
READ_ALOUD_VALIDATOR = Draft202012Validator(json.loads(
    (Path(__file__).parents[1] / "schema" / "read_aloud.schema.json").read_text(encoding="utf-8")))
GEMINI = PronConfig(enabled=True, provider="gemini", gemini_key="test-key", gemini_model="gemini-test")
ONE_SECOND = np.zeros(16000, dtype=np.float32)


def response_with(pronunciation):
    """A full /transcribe response around the given pronunciation object."""
    return {
        "schema_version": "1.0", "asr_model": "whisper-small", "language": "en", "transcript": "hello there",
        "features": {"duration_sec": 3.0, "word_count": 2, "speech_rate_wpm": 40.0,
                     "pause_count": 0, "total_pause_sec": 0, "longest_pause_sec": 0},
        "pronunciation": pronunciation,
    }


def schema_errors(pronunciation):
    return [e.message for e in VALIDATOR.iter_errors(response_with(pronunciation))]


# ---------------------------------------------------------------- configuration

class ConfigTest(unittest.TestCase):
    def test_disabled_by_default_and_gemini_is_the_default_provider(self):
        config = PronConfig.from_env({})
        self.assertEqual(config.status(), pron.STATUS_DISABLED)
        self.assertEqual(config.provider, "gemini")
        self.assertEqual(config.gemini_model, pron.DEFAULT_GEMINI_MODEL)

    def test_gemini_needs_only_its_key(self):
        config = PronConfig.from_env({"PRON_ENABLED": "true", "GEMINI_API_KEY": " k ",
                                      "PRON_GEMINI_MODEL": "gemini-4-carbon", "PRON_TIMEOUT_SEC": "90"})
        self.assertEqual(config.status(), pron.STATUS_ENABLED)
        self.assertEqual((config.gemini_key, config.gemini_model, config.timeout_sec), ("k", "gemini-4-carbon", 90.0))
        self.assertEqual(PronConfig.from_env({"PRON_ENABLED": "true"}).status(), pron.STATUS_MISCONFIGURED)

    def test_unknown_provider_is_misconfigured(self):
        config = PronConfig.from_env({"PRON_ENABLED": "true", "PRON_PROVIDER": "whisper", "GEMINI_API_KEY": "k"})
        self.assertEqual(config.status(), pron.STATUS_MISCONFIGURED)
        self.assertFalse(PronunciationScorer(config).active)


# ---------------------------------------------------------------- audio helpers

class AudioTest(unittest.TestCase):
    def test_float_samples_become_16_bit_little_endian_pcm(self):
        pcm = to_pcm16(np.array([0.0, 1.0, -1.0, 2.0, -2.0], dtype=np.float32))
        self.assertEqual(np.frombuffer(pcm, dtype="<i2").tolist(), [0, 32767, -32767, 32767, -32767])

    def test_wav_is_16_khz_mono_16_bit(self):
        with wave.open(io.BytesIO(to_wav(ONE_SECOND))) as w:
            self.assertEqual((w.getframerate(), w.getnchannels(), w.getsampwidth(), w.getnframes()),
                             (16000, 1, 2, 16000))

    def test_longest_accepted_audio_fits_the_gemini_inline_limit(self):
        # ASR_MAX_DURATION_SEC defaults to 300 s; Gemini accepts 20 MB per request, base64 included
        size = len(base64.b64encode(to_wav(np.zeros(16000 * 300, dtype=np.float32))))
        self.assertLess(size, 20 * 1024 * 1024 - 64 * 1024)


# ---------------------------------------------------------------- gemini

def gemini_reply(text, status=200, finish="STOP"):
    if status != 200:
        return httpx.Response(status, json={"error": {"code": status, "message": text}})
    return httpx.Response(200, json={"candidates": [
        {"content": {"parts": [{"text": text}]}, "finishReason": finish}]})


class FakeGemini:
    """httpx transport that records the request and answers with a canned response."""

    def __init__(self, response):
        self.response, self.request = response, None
        self.transport = httpx.MockTransport(self.handle)

    def handle(self, request):
        self.request = request
        if isinstance(self.response, Exception):
            raise self.response
        return self.response


class ParseGeminiTest(unittest.TestCase):
    def test_scores_are_rounded_clamped_and_marked_as_gemini(self):
        scores = parse_gemini_scores('{"accuracy": 81.26, "fluency": 104, "prosody": -3}')
        self.assertEqual(scores, {"accuracy": 81.3, "fluency": 100.0, "completeness": None,
                                  "prosody": 0.0, "source": "gemini"})
        self.assertEqual(schema_errors(scores), [])

    def test_code_fence_is_accepted(self):
        self.assertEqual(parse_gemini_scores('```json\n{"accuracy": 70, "fluency": 60, "prosody": null}\n```')
                         ["prosody"], None)

    def test_no_speech_gives_null(self):
        self.assertIsNone(parse_gemini_scores('{"accuracy": null, "fluency": null, "prosody": null}'))

    def test_invalid_answers_raise(self):
        for text in ("not json", "[1, 2]", '{"accuracy": "high", "fluency": 70, "prosody": 60}',
                     '{"accuracy": true, "fluency": 70, "prosody": 60}'):
            with self.subTest(text=text), self.assertRaises(PronunciationError):
                parse_gemini_scores(text)


class FinalSoundWordsTest(unittest.TestCase):
    def test_words_are_cleaned_deduplicated_and_capped(self):
        words = parse_final_sound_words(
            '{"accuracy": 60, "fluency": 55, "prosody": 50, '
            '"final_sound_words": ["Work.", "work", "two words", "it\'s", "a1", "lives", "jobs", "asked", "cats"]}')
        self.assertEqual(words, ["work", "it's", "lives", "jobs", "asked"])

    def test_missing_or_invalid_list_gives_none(self):
        self.assertIsNone(parse_final_sound_words('{"accuracy": 60, "fluency": 55, "prosody": 50}'))
        self.assertIsNone(parse_final_sound_words('{"final_sound_words": "work"}'))
        self.assertIsNone(parse_final_sound_words("not json"))

    def test_free_speech_asks_for_the_words_and_returns_them(self):
        fake = FakeGemini(gemini_reply('{"accuracy": 60, "fluency": 55, "prosody": 50, "final_sound_words": ["work"]}'))
        scores = gemini_assess(GEMINI, ONE_SECOND, transport=fake.transport)
        self.assertEqual(scores["final_sound_words"], ["work"])
        self.assertEqual(schema_errors(scores), [])
        body = json.loads(fake.request.content)
        self.assertIn("final_sound_words", body["generationConfig"]["responseSchema"]["required"])
        self.assertIn("final_sound_words", body["systemInstruction"]["parts"][0]["text"])

    def test_read_aloud_does_not_ask_for_the_words(self):
        fake = FakeGemini(gemini_reply('{"accuracy": 70, "fluency": 80, "prosody": 60, "mispronounced": []}'))
        scores = gemini_assess(GEMINI, ONE_SECOND, transport=fake.transport, reference_text="She watched the buses.")
        self.assertNotIn("final_sound_words", scores)
        body = json.loads(fake.request.content)
        self.assertNotIn("final_sound_words", body["generationConfig"]["responseSchema"]["properties"])
        self.assertNotIn("final_sound_words", body["systemInstruction"]["parts"][0]["text"])


class GeminiAssessTest(unittest.TestCase):
    def test_sends_wav_audio_with_the_key_in_a_header_and_reads_the_scores(self):
        fake = FakeGemini(gemini_reply('{"accuracy": 82, "fluency": 75, "prosody": 70}'))
        scores = gemini_assess(GEMINI, ONE_SECOND, transport=fake.transport)

        self.assertEqual(scores, {"accuracy": 82.0, "fluency": 75.0, "completeness": None,
                                  "prosody": 70.0, "source": "gemini"})
        request = fake.request
        self.assertEqual(request.url.path, "/v1beta/models/gemini-test:generateContent")
        self.assertNotIn("test-key", str(request.url))
        self.assertEqual(request.headers["x-goog-api-key"], "test-key")
        body = json.loads(request.content)
        audio = body["contents"][0]["parts"][1]["inlineData"]
        self.assertEqual(audio["mimeType"], "audio/wav")
        self.assertTrue(base64.b64decode(audio["data"]).startswith(b"RIFF"))
        self.assertEqual(body["generationConfig"]["temperature"], 0)
        self.assertEqual(body["generationConfig"]["responseMimeType"], "application/json")
        self.assertIn("accent is not an error", body["systemInstruction"]["parts"][0]["text"])

    def test_thought_parts_are_ignored(self):
        reply = httpx.Response(200, json={"candidates": [{"content": {"parts": [
            {"text": "thinking about it", "thought": True},
            {"text": '{"accuracy": 60, "fluency": 55, "prosody": 50}'}]}}]})
        self.assertEqual(gemini_assess(GEMINI, ONE_SECOND, transport=FakeGemini(reply).transport)["accuracy"], 60.0)

    def test_raw_text_is_given_to_the_sink(self):
        raw = []
        gemini_assess(GEMINI, ONE_SECOND, transport=FakeGemini(
            gemini_reply('{"accuracy": 60, "fluency": 55, "prosody": 50}')).transport, raw_sink=raw)
        self.assertEqual(raw, ['{"accuracy": 60, "fluency": 55, "prosody": 50}'])

    def test_failures_raise_without_leaking_the_key(self):
        cases = {
            "http error": gemini_reply("API key not valid", status=400),
            "no candidate": httpx.Response(200, json={"promptFeedback": {"blockReason": "OTHER"}}),
            "empty text": gemini_reply("", finish="MAX_TOKENS"),
            "timeout": httpx.ReadTimeout("timed out"),
            "network": httpx.ConnectError("connection refused"),
        }
        for name, response in cases.items():
            with self.subTest(name), self.assertRaises(PronunciationError) as ctx:
                gemini_assess(GEMINI, ONE_SECOND, transport=FakeGemini(response).transport)
            self.assertNotIn("test-key", str(ctx.exception))


# ---------------------------------------------------------------- scorer

class ScorerTest(unittest.TestCase):
    def test_disabled_scorer_never_calls_the_provider(self):
        def assess(_config, _samples):
            raise AssertionError("the provider must not be called")
        scorer = PronunciationScorer(PronConfig(enabled=False), assess)
        self.assertEqual(scorer.score(ONE_SECOND), (None, 0.0))

    def test_uses_the_provider_of_the_configuration(self):
        self.assertIs(PronunciationScorer(GEMINI)._assess, pron.gemini_assess)

    def test_returns_the_provider_scores(self):
        expected = {"accuracy": 82.0, "fluency": 75.0, "completeness": None, "prosody": 70.0, "source": "gemini"}
        scores, elapsed = PronunciationScorer(GEMINI, lambda _c, _s: expected).score(ONE_SECOND)
        self.assertEqual(scores, expected)
        self.assertGreaterEqual(elapsed, 0.0)

    def test_provider_failure_gives_null_instead_of_an_error(self):
        def failing(_config, _samples):
            raise PronunciationError("Gemini HTTP 429: quota exceeded")
        with self.assertLogs("asr_service.pronunciation", level="WARNING"):
            scores, _ = PronunciationScorer(GEMINI, failing).score(ONE_SECOND)
        self.assertIsNone(scores)


# ---------------------------------------------------------------- /transcribe endpoint

def wav_bytes(seconds=1.0):
    """A short 16 kHz mono tone, readable by faster-whisper's decoder."""
    t = np.arange(int(16000 * seconds)) / 16000
    return to_wav((0.3 * np.sin(2 * np.pi * 220 * t)).astype(np.float32))


class FakeWhisper:
    def transcribe(self, _samples, **_kwargs):
        words = [SimpleNamespace(start=0.0, end=0.3), SimpleNamespace(start=0.4, end=0.8)]
        return [SimpleNamespace(text=" Hello there", words=words)], None


class TranscribeEndpointTest(unittest.TestCase):
    """POST /transcribe with a fake Whisper model and a fake provider: checks the wiring and the contract."""

    @classmethod
    def setUpClass(cls):
        import app as service  # imports faster_whisper, but no model is loaded until startup
        from fastapi.testclient import TestClient
        cls.service = service
        cls.client = TestClient(service.app)  # used without "with": the real Whisper model is never loaded

    def setUp(self):
        self.saved = (self.service.state["model"], self.service.pron_scorer)
        self.service.state["model"] = FakeWhisper()

    def tearDown(self):
        self.service.state["model"], self.service.pron_scorer = self.saved

    def post(self):
        return self.client.post("/transcribe", files={"audio": ("a.wav", wav_bytes(), "audio/wav")})

    def test_gemini_scores_are_returned_and_valid(self):
        fake = FakeGemini(gemini_reply('{"accuracy": 81, "fluency": 74, "prosody": 66}'))
        self.service.pron_scorer = PronunciationScorer(
            GEMINI, lambda config, samples: gemini_assess(config, samples, transport=fake.transport))
        r = self.post()
        self.assertEqual(r.status_code, 200)
        body = r.json()
        self.assertEqual(body["pronunciation"], {"accuracy": 81.0, "fluency": 74.0, "completeness": None,
                                                 "prosody": 66.0, "source": "gemini"})
        self.assertEqual(body["transcript"], "Hello there")
        self.assertIn("x-pronunciation-sec", r.headers)
        self.assertEqual(list(VALIDATOR.iter_errors(body)), [])

    def test_final_sound_words_are_kept_only_when_the_transcript_has_them(self):
        fake = FakeGemini(gemini_reply(
            '{"accuracy": 61, "fluency": 58, "prosody": 55, "final_sound_words": ["there", "work"]}'))
        self.service.pron_scorer = PronunciationScorer(
            GEMINI, lambda config, samples: gemini_assess(config, samples, transport=fake.transport))
        body = self.post().json()
        self.assertEqual(body["pronunciation"]["final_sound_words"], ["there"])
        self.assertEqual(list(VALIDATOR.iter_errors(body)), [])

    def test_provider_failure_keeps_the_transcript_and_sends_null(self):
        fake = FakeGemini(gemini_reply("quota exceeded", status=429))
        self.service.pron_scorer = PronunciationScorer(
            GEMINI, lambda config, samples: gemini_assess(config, samples, transport=fake.transport))
        with self.assertLogs("asr_service.pronunciation", level="WARNING"):
            r = self.post()
        self.assertEqual(r.status_code, 200)
        self.assertIsNone(r.json()["pronunciation"])
        self.assertEqual(r.json()["transcript"], "Hello there")

    def test_disabled_sends_null(self):
        self.service.pron_scorer = PronunciationScorer(PronConfig(enabled=False))
        r = self.post()
        self.assertEqual(r.status_code, 200)
        self.assertIsNone(r.json()["pronunciation"])

    def test_health_reports_the_pronunciation_status(self):
        self.service.pron_scorer = PronunciationScorer(PronConfig(enabled=True, provider="gemini"))
        self.assertEqual(self.client.get("/health").json()["pronunciation"], pron.STATUS_MISCONFIGURED)


# ---------------------------------------------------------------- read-aloud practice (KG v1)

class ReadAloudCompareTest(unittest.TestCase):

    def test_practice_marks_are_removed_from_the_reference(self):
        import read_aloud
        self.assertEqual(read_aloud.clean_reference("Turn_it_off ↗ and nex(t) week ↘."), "Turn it off and next week .")

    def test_completeness_and_missed_words_follow_the_reference_order(self):
        import read_aloud
        result = read_aloud.compare("She watched the buses.", "she watch the buses")
        self.assertEqual(result, {"completeness": 75.0, "missed_words": ["watched"]})
        self.assertEqual(read_aloud.compare("Hello there.", "Hello, there!"), {"completeness": 100.0, "missed_words": []})
        self.assertEqual(read_aloud.compare("...", "anything"), {"completeness": None, "missed_words": []})


class ReadAloudGeminiTest(unittest.TestCase):

    def test_reference_text_is_sent_and_only_its_words_are_kept_as_mispronounced(self):
        fake = FakeGemini(gemini_reply(
            '{"accuracy": 70, "fluency": 80, "prosody": 60, "mispronounced": ["Watched", "zebra", "watched"]}'))
        scores = gemini_assess(GEMINI, ONE_SECOND, transport=fake.transport, reference_text="She watched the buses.")
        self.assertEqual(scores["mispronounced_words"], ["watched"])
        self.assertEqual(scores["accuracy"], 70.0)
        body = json.loads(fake.request.content)
        self.assertIn("She watched the buses.", body["contents"][0]["parts"][0]["text"])
        self.assertIn("READ-ALOUD", body["systemInstruction"]["parts"][0]["text"])
        self.assertIn("mispronounced", body["generationConfig"]["responseSchema"]["properties"])

    def test_free_speech_request_is_unchanged(self):
        fake = FakeGemini(gemini_reply('{"accuracy": 70, "fluency": 80, "prosody": 60}'))
        scores = gemini_assess(GEMINI, ONE_SECOND, transport=fake.transport)
        self.assertNotIn("mispronounced_words", scores)
        body = json.loads(fake.request.content)
        self.assertNotIn("READ-ALOUD", body["systemInstruction"]["parts"][0]["text"])


class ReadAloudEndpointTest(unittest.TestCase):
    """POST /read-aloud with a fake Whisper ("Hello there") and a fake provider."""

    @classmethod
    def setUpClass(cls):
        import app as service
        from fastapi.testclient import TestClient
        cls.service = service
        cls.client = TestClient(service.app)

    def setUp(self):
        self.saved = (self.service.state["model"], self.service.pron_scorer)
        self.service.state["model"] = FakeWhisper()

    def tearDown(self):
        self.service.state["model"], self.service.pron_scorer = self.saved

    def post(self, reference):
        return self.client.post("/read-aloud", files={"audio": ("a.wav", wav_bytes(), "audio/wav")},
                                data={"reference_text": reference})

    def test_scores_completeness_and_words(self):
        fake = FakeGemini(gemini_reply('{"accuracy": 81, "fluency": 74, "prosody": 66, "mispronounced": ["friend"]}'))
        self.service.pron_scorer = PronunciationScorer(
            GEMINI, lambda config, samples, reference_text=None: gemini_assess(
                config, samples, transport=fake.transport, reference_text=reference_text))
        r = self.post("Hello there, my friend ↘")
        self.assertEqual(r.status_code, 200)
        body = r.json()
        self.assertEqual(body["reference_text"], "Hello there, my friend")
        self.assertEqual(body["transcript"], "Hello there")
        self.assertEqual(body["completeness"], 50.0)
        self.assertEqual(body["missed_words"], ["my", "friend"])
        self.assertEqual(body["pronunciation"], {"accuracy": 81.0, "fluency": 74.0, "completeness": 50.0,
                                                 "prosody": 66.0, "source": "gemini"})
        self.assertEqual(body["mispronounced_words"], ["friend"])
        self.assertEqual(list(READ_ALOUD_VALIDATOR.iter_errors(body)), [])

    def test_without_scoring_the_comparison_is_still_returned(self):
        self.service.pron_scorer = PronunciationScorer(PronConfig(enabled=False))
        body = self.post("Hello there").json()
        self.assertIsNone(body["pronunciation"])
        self.assertEqual(body["completeness"], 100.0)
        self.assertEqual(body["mispronounced_words"], [])
        self.assertEqual(list(READ_ALOUD_VALIDATOR.iter_errors(body)), [])

    def test_reference_without_words_is_rejected(self):
        r = self.post("↗ ↘ ...")
        self.assertEqual(r.status_code, 400)
        self.assertEqual(r.json()["code"], "BAD_REFERENCE")


if __name__ == "__main__":
    unittest.main()

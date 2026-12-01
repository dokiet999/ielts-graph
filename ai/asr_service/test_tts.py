"""Unit tests for Kokoro/Piper local TTS engine and POST /synthesize endpoint."""
import unittest

import numpy as np
from fastapi.testclient import TestClient

import app as service
from tts_engine import TtsConfig, TtsEngine


class FakeKokoroBackend:
    def __init__(self):
        self.calls = []

    def create(self, text, voice, speed, lang):
        self.calls.append((text, voice, speed, lang))
        return np.zeros(2400, dtype=np.float32), 24000


class TtsEngineTest(unittest.TestCase):
    def setUp(self):
        self.saved_tts = service.tts_engine
        self.client = TestClient(service.app)

    def tearDown(self):
        service.tts_engine = self.saved_tts

    def test_synthesize_returns_wav_when_backend_ready(self):
        fake = FakeKokoroBackend()
        service.tts_engine = TtsEngine(TtsConfig(provider="kokoro"), backend=fake)

        r = self.client.post(
            "/synthesize",
            json={"text": "Welcome to our hotel.", "accent": "UK", "gender": "MALE", "speed": 1.0},
        )
        self.assertEqual(r.status_code, 200)
        self.assertEqual(r.headers["content-type"], "audio/wav")
        self.assertTrue(r.content.startswith(b"RIFF"))
        self.assertEqual(fake.calls[0], ("Welcome to our hotel.", "bm_george", 1.0, "en-gb"))

    def test_synthesize_returns_503_when_disabled_or_missing_weights(self):
        service.tts_engine = TtsEngine(TtsConfig(provider="disabled"))
        r = self.client.post("/synthesize", json={"text": "Hello"})
        self.assertEqual(r.status_code, 503)
        self.assertEqual(r.json()["code"], "TTS_UNAVAILABLE")

        health = self.client.get("/health").json()
        self.assertIn("tts", health)
        self.assertFalse(health["tts"]["ready"])


if __name__ == "__main__":
    unittest.main()

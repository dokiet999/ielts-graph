"""Local neural TTS synthesis for realtime English conversation (Kokoro-ONNX or Piper).

Provides POST /synthesize support with accent (US / UK) and voice gender (FEMALE / MALE) mapping.
Supports automatic download of lightweight int8 Kokoro ONNX weights (~88MB model + ~27MB voices)
during app lifespan startup when TTS_AUTO_DOWNLOAD=true (default).
When local ONNX model weights are not present on disk, reports ready=False cleanly via HTTP 503
so clients can fall back smoothly to browser Web Speech API without interrupting dialogue.
"""
from __future__ import annotations

import io
import logging
import os
import wave
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Optional

import httpx
import numpy as np

log = logging.getLogger("asr_service.tts")

DEFAULT_SAMPLE_RATE = 24000
KOKORO_MODEL_URL = (
    "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/kokoro-v1.0.int8.onnx"
)
KOKORO_VOICES_URL = (
    "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.0/voices-v1.0.bin"
)

KOKORO_VOICES = {
    ("US", "FEMALE"): "af_heart",
    ("US", "MALE"): "am_adam",
    ("UK", "FEMALE"): "bf_emma",
    ("UK", "MALE"): "bm_george",
}

try:
    from kokoro_onnx import Kokoro  # type: ignore

    HAS_KOKORO = True
except ImportError:
    Kokoro = None  # type: ignore
    HAS_KOKORO = False

try:
    from piper.voice import PiperVoice  # type: ignore

    HAS_PIPER = True
except ImportError:
    PiperVoice = None  # type: ignore
    HAS_PIPER = False


class TtsUnavailableError(Exception):
    """Raised when no local neural TTS model is ready to synthesize audio."""


@dataclass(frozen=True)
class TtsConfig:
    provider: str = "kokoro"
    kokoro_model_path: Optional[str] = None
    kokoro_voices_path: Optional[str] = None
    auto_download: bool = True
    piper_models: dict[tuple[str, str], str] = None  # type: ignore

    @staticmethod
    def from_env(env=None) -> "TtsConfig":
        env = os.environ if env is None else env
        clean = lambda name: (env.get(name) or "").strip() or None
        default_dir = os.path.join(os.path.dirname(__file__), "models")
        full_fp32 = os.path.join(default_dir, "kokoro-v1.0.onnx")
        int8_model = os.path.join(default_dir, "kokoro-v1.0.int8.onnx")
        default_model = full_fp32 if os.path.isfile(full_fp32) else int8_model
        kokoro_model = clean("KOKORO_MODEL_PATH") or default_model
        kokoro_voices = clean("KOKORO_VOICES_PATH") or os.path.join(default_dir, "voices-v1.0.bin")
        auto_dl = (env.get("TTS_AUTO_DOWNLOAD", "true") or "true").strip().lower() in {"1", "true", "yes"}
        piper_map = {}
        for accent in ("US", "UK"):
            for gender in ("FEMALE", "MALE"):
                val = clean(f"PIPER_MODEL_{accent}_{gender}")
                if val:
                    piper_map[(accent, gender)] = val
        return TtsConfig(
            provider=(clean("TTS_PROVIDER") or "kokoro").lower(),
            kokoro_model_path=kokoro_model,
            kokoro_voices_path=kokoro_voices,
            auto_download=auto_dl,
            piper_models=piper_map,
        )


def samples_to_wav_bytes(samples: np.ndarray, sample_rate: int = DEFAULT_SAMPLE_RATE) -> bytes:
    """Encodes float32 [-1, 1] or int16 mono audio into 16-bit PCM WAV bytes."""
    arr = np.asarray(samples)
    if arr.dtype != np.int16:
        clipped = np.clip(arr.astype(np.float32), -1.0, 1.0)
        arr = (clipped * 32767.0).astype("<i2")
    else:
        arr = arr.astype("<i2")
    buf = io.BytesIO()
    with wave.open(buf, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(int(sample_rate))
        w.writeframes(arr.tobytes())
    return buf.getvalue()


def _download_file(url: str, dest_path: Path) -> None:
    dest_path.parent.mkdir(parents=True, exist_ok=True)
    part_path = dest_path.with_suffix(dest_path.suffix + ".part")
    log.info("Downloading Kokoro TTS asset from %s -> %s", url, dest_path)
    try:
        with httpx.Client(follow_redirects=True, timeout=180.0) as client:
            with client.stream("GET", url) as resp:
                resp.raise_for_status()
                with open(part_path, "wb") as out:
                    for chunk in resp.iter_bytes(chunk_size=1024 * 256):
                        out.write(chunk)
        part_path.replace(dest_path)
        log.info("Downloaded %s (%.1f MB)", dest_path.name, dest_path.stat().st_size / (1024 * 1024))
    except Exception:
        part_path.unlink(missing_ok=True)
        raise


class TtsEngine:
    """Lazy-loading neural TTS engine supporting Kokoro-ONNX and Piper."""

    def __init__(self, config: TtsConfig, backend: Any = None):
        self.config = config
        self._backend = backend
        self._piper_cache: dict[str, Any] = {}

    def ensure_models_downloaded(self) -> bool:
        """Downloads default Kokoro int8 model and voices if missing and TTS_AUTO_DOWNLOAD=true."""
        if self.config.provider != "kokoro" or not HAS_KOKORO or not self.config.auto_download:
            return False
        if not self.config.kokoro_model_path or not self.config.kokoro_voices_path:
            return False
        model_path = Path(self.config.kokoro_model_path)
        voices_path = Path(self.config.kokoro_voices_path)
        try:
            if not model_path.is_file():
                _download_file(KOKORO_MODEL_URL, model_path)
            if not voices_path.is_file():
                _download_file(KOKORO_VOICES_URL, voices_path)
            return model_path.is_file() and voices_path.is_file()
        except Exception as exc:
            log.warning("Could not auto-download Kokoro TTS models (%s); /synthesize will return 503", exc)
            return False

    def status_info(self) -> dict:
        if self.config.provider == "disabled":
            return {"ready": False, "provider": "disabled", "reason": "TTS_PROVIDER=disabled"}
        if self._backend is not None:
            return {"ready": True, "provider": self.config.provider, "reason": None}
        if self.config.provider == "kokoro":
            if not HAS_KOKORO:
                return {"ready": False, "provider": "kokoro", "reason": "kokoro-onnx package not installed"}
            if not (self.config.kokoro_model_path and os.path.isfile(self.config.kokoro_model_path)):
                return {
                    "ready": False,
                    "provider": "kokoro",
                    "reason": f"Missing model file: {self.config.kokoro_model_path}",
                }
            if not (self.config.kokoro_voices_path and os.path.isfile(self.config.kokoro_voices_path)):
                return {
                    "ready": False,
                    "provider": "kokoro",
                    "reason": f"Missing voices file: {self.config.kokoro_voices_path}",
                }
            return {"ready": True, "provider": "kokoro", "reason": None}
        if self.config.provider == "piper":
            if not HAS_PIPER:
                return {"ready": False, "provider": "piper", "reason": "piper-tts package not installed"}
            existing = [p for p in (self.config.piper_models or {}).values() if os.path.isfile(p)]
            if not existing:
                return {"ready": False, "provider": "piper", "reason": "No PIPER_MODEL_* .onnx files found"}
            return {"ready": True, "provider": "piper", "reason": None}
        return {"ready": False, "provider": self.config.provider, "reason": "Unsupported TTS_PROVIDER"}

    def _get_kokoro(self) -> Any:
        if self._backend is not None:
            return self._backend
        info = self.status_info()
        if not info["ready"]:
            raise TtsUnavailableError(info["reason"] or "Kokoro TTS unavailable")
        try:
            self._backend = Kokoro(self.config.kokoro_model_path, self.config.kokoro_voices_path)
            return self._backend
        except Exception as exc:
            raise TtsUnavailableError(f"Failed to load Kokoro model: {exc}") from exc

    def _get_piper_voice(self, accent: str, gender: str) -> Any:
        if self._backend is not None:
            return self._backend
        if not HAS_PIPER:
            raise TtsUnavailableError("piper-tts package not installed")
        models = self.config.piper_models or {}
        model_path = models.get((accent, gender)) or next(iter(models.values()), None)
        if not model_path or not os.path.isfile(model_path):
            raise TtsUnavailableError(f"Piper model not found for {accent}/{gender}")
        if model_path not in self._piper_cache:
            self._piper_cache[model_path] = PiperVoice.load(model_path)
        return self._piper_cache[model_path]

    def synthesize(
        self,
        text: str,
        accent: str = "US",
        gender: str = "FEMALE",
        speed: float = 1.0,
    ) -> bytes:
        clean_text = (text or "").strip()
        if not clean_text:
            raise ValueError("Text must not be empty")
        norm_accent = "UK" if (accent or "").upper() in {"UK", "GB", "EN-GB"} else "US"
        norm_gender = "MALE" if (gender or "").upper() == "MALE" else "FEMALE"
        clamped_speed = min(1.4, max(0.75, float(speed or 1.0)))

        if self.config.provider == "disabled":
            raise TtsUnavailableError("TTS is disabled")

        if self.config.provider == "kokoro":
            kokoro = self._get_kokoro()
            voice = KOKORO_VOICES.get((norm_accent, norm_gender), "af_heart")
            lang = "en-gb" if norm_accent == "UK" else "en-us"
            samples, sr = kokoro.create(clean_text, voice=voice, speed=clamped_speed, lang=lang)
            return samples_to_wav_bytes(samples, sr)

        if self.config.provider == "piper":
            voice = self._get_piper_voice(norm_accent, norm_gender)
            buf = io.BytesIO()
            with wave.open(buf, "wb") as wav_file:
                voice.synthesize(clean_text, wav_file)
            return buf.getvalue()

        raise TtsUnavailableError(f"Unsupported TTS provider: {self.config.provider}")

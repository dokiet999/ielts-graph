"""Acoustic pronunciation assessment using Praat (parselmouth) + Wav2Vec2 CTC GOP / Whisper word confidence.

Provides deterministic acoustic measurements without relying on a generative LLM:
1. Pitch & Prosody: Praat (parselmouth) F0 contour in semitones + syllable intensity dynamics + HNR,
   with a pure-NumPy autocorrelation fallback when parselmouth is not installed.
2. Phoneme/Word Accuracy: Optional Wav2Vec2 CTC ONNX phoneme model (WAV2VEC2_ONNX_PATH via onnxruntime)
   combined with Whisper word-level acoustic probabilities.
3. Fluency: Speech rate, pause ratio, longest pause, and phonation ratio.
"""
from __future__ import annotations

import logging
import os
import re
from dataclasses import dataclass
from typing import Any, Optional, Sequence

import numpy as np

log = logging.getLogger("asr_service.acoustic")

SAMPLE_RATE = 16000
PAUSE_MIN_SEC = 0.5

try:
    import parselmouth  # type: ignore

    HAS_PARSELMOUTH = True
except ImportError:
    parselmouth = None  # type: ignore
    HAS_PARSELMOUTH = False

try:
    import onnxruntime as ort  # type: ignore

    HAS_ORT = True
except ImportError:
    ort = None  # type: ignore
    HAS_ORT = False


@dataclass
class Wav2Vec2GopSession:
    """Optional Wav2Vec2 CTC ONNX acoustic model for phoneme Goodness-of-Pronunciation (GOP) scoring."""

    model_path: Optional[str] = None
    _session: Any = None
    _input_name: Optional[str] = None
    _load_attempted: bool = False

    @classmethod
    def from_env(cls) -> "Wav2Vec2GopSession":
        path = (os.getenv("WAV2VEC2_ONNX_PATH") or "").strip() or None
        return cls(model_path=path)

    def _ensure_loaded(self) -> bool:
        if self._session is not None:
            return True
        if self._load_attempted or not self.model_path or not HAS_ORT:
            return False
        self._load_attempted = True
        if not os.path.isfile(self.model_path):
            log.warning("WAV2VEC2_ONNX_PATH not found at %s; using Whisper + Praat acoustic GOP", self.model_path)
            return False
        try:
            self._session = ort.InferenceSession(self.model_path, providers=["CPUExecutionProvider"])
            self._input_name = self._session.get_inputs()[0].name
            log.info("Loaded Wav2Vec2 ONNX phoneme model from %s", self.model_path)
            return True
        except Exception as exc:
            log.warning("Could not load Wav2Vec2 ONNX model (%s); falling back to Whisper + Praat", exc)
            self._session = None
            return False

    def score_frames(self, samples: np.ndarray) -> Optional[float]:
        """Returns mean non-blank CTC frame confidence in [0, 100], or None if Wav2Vec2 ONNX is inactive."""
        if not self._ensure_loaded():
            return None
        audio = np.asarray(samples, dtype=np.float32)
        if len(audio) < SAMPLE_RATE // 4:
            return None
        std = float(np.std(audio))
        norm = (audio - float(np.mean(audio))) / (std if std > 1e-6 else 1.0)
        # Process up to 20s in one pass on CPU
        norm = norm[: SAMPLE_RATE * 20]
        try:
            logits = self._session.run(None, {self._input_name: norm[None, :]})[0]
            logits = np.asarray(logits, dtype=np.float32)
            if logits.ndim == 3:
                logits = logits[0]
            logits = logits - np.max(logits, axis=-1, keepdims=True)
            exp_l = np.exp(logits)
            probs = exp_l / np.sum(exp_l, axis=-1, keepdims=True)
            top_probs = np.max(probs, axis=-1)
            top_ids = np.argmax(probs, axis=-1)
            # Token id 0 is CTC blank in HuggingFace Wav2Vec2 phoneme models
            non_blank = top_probs[top_ids != 0]
            if len(non_blank) == 0:
                return 45.0
            return _clamp_round(float(np.mean(non_blank)) * 100.0)
        except Exception as exc:
            log.warning("Wav2Vec2 inference failed (%s); falling back to Whisper + Praat", exc)
            return None


_DEFAULT_W2V2 = Wav2Vec2GopSession.from_env()


def _clamp_round(value: float, lo: float = 0.0, hi: float = 100.0) -> float:
    return round(min(hi, max(lo, float(value))), 1)


def _extract_praat_prosody(samples: np.ndarray, sample_rate: int = SAMPLE_RATE) -> dict:
    """Extracts F0 pitch variation, intensity variation, and HNR using Praat (parselmouth)."""
    sound = parselmouth.Sound(np.asarray(samples, dtype=np.float64), sampling_frequency=float(sample_rate))
    pitch = sound.to_pitch_ac(time_step=0.02, pitch_floor=75.0, pitch_ceiling=450.0)
    f0_values = pitch.selected_array["frequency"]
    total_frames = max(1, len(f0_values))
    voiced = f0_values[f0_values > 0]
    voiced_ratio = float(len(voiced) / total_frames)

    if len(voiced) >= 3:
        median_f0 = float(np.median(voiced))
        semitones = 12.0 * np.log2(voiced / max(1e-6, median_f0))
        f0_mean_hz = float(np.mean(voiced))
        f0_std_st = float(np.std(semitones))
    else:
        f0_mean_hz = 0.0
        f0_std_st = 0.0

    intensity = sound.to_intensity(minimum_pitch=75.0, time_step=0.02)
    int_vals = intensity.values[0]
    active_int = int_vals[int_vals > (np.max(int_vals) - 25.0)] if len(int_vals) > 0 else int_vals
    energy_std_db = float(np.std(active_int)) if len(active_int) >= 3 else 0.0

    try:
        hnr = sound.to_harmonicity_cc(time_step=0.02, minimum_pitch=75.0)
        hnr_vals = hnr.values[0]
        valid_hnr = hnr_vals[hnr_vals > -100.0]
        hnr_mean = float(np.mean(valid_hnr)) if len(valid_hnr) > 0 else 8.0
    except Exception:
        hnr_mean = 8.0

    return {
        "prosody_engine": "praat",
        "f0_mean_hz": round(f0_mean_hz, 1),
        "f0_std_semitones": round(f0_std_st, 2),
        "energy_std_db": round(energy_std_db, 2),
        "voiced_ratio": round(voiced_ratio, 3),
        "hnr_db": round(hnr_mean, 2),
    }


def _extract_numpy_prosody(samples: np.ndarray, sample_rate: int = SAMPLE_RATE) -> dict:
    """Pure-NumPy fallback pitch/energy analyzer when praat-parselmouth is not installed."""
    audio = np.asarray(samples, dtype=np.float32)
    frame_len = int(0.04 * sample_rate)
    hop_len = int(0.02 * sample_rate)
    if len(audio) < frame_len:
        return {
            "prosody_engine": "numpy",
            "f0_mean_hz": 0.0,
            "f0_std_semitones": 0.0,
            "energy_std_db": 0.0,
            "voiced_ratio": 0.0,
            "hnr_db": 8.0,
        }

    min_lag = max(1, int(sample_rate / 400.0))
    max_lag = min(frame_len - 1, int(sample_rate / 75.0))
    window = np.hanning(frame_len).astype(np.float32)

    f0_list = []
    db_list = []
    hnr_list = []
    rms_all = []

    for start in range(0, len(audio) - frame_len + 1, hop_len):
        frame = audio[start : start + frame_len]
        rms = float(np.sqrt(np.mean(frame * frame) + 1e-12))
        rms_all.append(rms)
        db_list.append(20.0 * float(np.log10(max(rms, 1e-6))))

    peak_rms = max(rms_all) if rms_all else 0.0
    energy_gate = max(1e-4, peak_rms * 0.12)

    for idx, start in enumerate(range(0, len(audio) - frame_len + 1, hop_len)):
        if rms_all[idx] < energy_gate:
            continue
        frame = (audio[start : start + frame_len] - float(np.mean(audio[start : start + frame_len]))) * window
        energy = float(np.dot(frame, frame))
        if energy < 1e-8:
            continue
        ac = np.correlate(frame, frame, mode="full")[frame_len - 1 :]
        norm_ac = ac / energy
        search = norm_ac[min_lag : max_lag + 1]
        if len(search) == 0:
            continue
        best_rel = int(np.argmax(search))
        peak_val = float(search[best_rel])
        if peak_val >= 0.45:
            lag = min_lag + best_rel
            f0_list.append(sample_rate / float(lag))
            clarity_ratio = max(1e-3, peak_val / max(1e-3, 1.0 - min(0.98, peak_val)))
            hnr_list.append(10.0 * float(np.log10(clarity_ratio)))

    total_frames = max(1, len(rms_all))
    voiced_ratio = len(f0_list) / float(total_frames)
    if len(f0_list) >= 3:
        voiced = np.asarray(f0_list, dtype=np.float64)
        median_f0 = float(np.median(voiced))
        semitones = 12.0 * np.log2(voiced / max(1e-6, median_f0))
        f0_mean_hz = float(np.mean(voiced))
        f0_std_st = float(np.std(semitones))
    else:
        f0_mean_hz = 0.0
        f0_std_st = 0.0

    db_arr = np.asarray(db_list, dtype=np.float64)
    active_db = db_arr[db_arr > (float(np.max(db_arr)) - 25.0)] if len(db_arr) > 0 else db_arr
    energy_std_db = float(np.std(active_db)) if len(active_db) >= 3 else 0.0
    hnr_mean = float(np.mean(hnr_list)) if hnr_list else 8.0

    return {
        "prosody_engine": "numpy",
        "f0_mean_hz": round(f0_mean_hz, 1),
        "f0_std_semitones": round(f0_std_st, 2),
        "energy_std_db": round(energy_std_db, 2),
        "voiced_ratio": round(voiced_ratio, 3),
        "hnr_db": round(hnr_mean, 2),
    }


def extract_prosody_metrics(samples: np.ndarray, sample_rate: int = SAMPLE_RATE) -> dict:
    if HAS_PARSELMOUTH:
        try:
            return _extract_praat_prosody(samples, sample_rate)
        except Exception as exc:
            log.warning("Praat extraction failed (%s), using NumPy fallback", exc)
    return _extract_numpy_prosody(samples, sample_rate)


def _clean_word(raw: str) -> str:
    return re.sub(r"^[^A-Za-z0-9']+|[^A-Za-z0-9']+$", "", (raw or "").strip())


def compute_acoustic_assessment(
    samples: np.ndarray,
    words: Optional[Sequence[Any]] = None,
    duration_sec: Optional[float] = None,
    transcript: str = "",
    w2v2_session: Optional[Wav2Vec2GopSession] = None,
) -> Optional[dict]:
    """Computes both schema-compliant `pronunciation` and rich `acoustic_details` for KG error mapping."""
    audio = np.asarray(samples, dtype=np.float32)
    dur = float(duration_sec) if duration_sec is not None else len(audio) / float(SAMPLE_RATE)
    if dur <= 0.0 or len(audio) == 0:
        return None

    word_list = list(words or [])
    word_count = len((transcript or "").split()) or len(word_list)
    if word_count == 0 and float(np.max(np.abs(audio))) < 1e-4:
        return None

    prosody_metrics = extract_prosody_metrics(audio, SAMPLE_RATE)

    # 1. Word-level & phoneme GOP accuracy
    probs = []
    mispronounced_words = []
    pauses = []
    spoken_dur = 0.0

    for idx, w in enumerate(word_list):
        start = float(getattr(w, "start", 0.0) or 0.0)
        end = float(getattr(w, "end", start) or start)
        if end > start:
            spoken_dur += (end - start)
        if idx > 0:
            prev_end = float(getattr(word_list[idx - 1], "end", start) or start)
            gap = start - prev_end
            if gap >= PAUSE_MIN_SEC:
                pauses.append(gap)

        prob = getattr(w, "probability", None)
        if isinstance(prob, (int, float)):
            p_clamped = min(1.0, max(0.0, float(prob)))
            probs.append(p_clamped)
            cleaned = _clean_word(getattr(w, "word", ""))
            if p_clamped < 0.62 and len(cleaned) >= 2 and len(mispronounced_words) < 8:
                mispronounced_words.append(
                    {
                        "word": cleaned,
                        "confidence": round(p_clamped * 100.0, 1),
                        "start": round(start, 2),
                        "end": round(end, 2),
                    }
                )

    w2v2_score = (w2v2_session or _DEFAULT_W2V2).score_frames(audio)
    hnr_component = min(100.0, max(35.0, 45.0 + prosody_metrics["hnr_db"] * 3.0))

    if probs:
        whisper_acc = float(np.mean(probs)) * 100.0
        # Slight boost because native/clear speech with Whisper small averages ~0.82 probability
        whisper_acc = min(100.0, whisper_acc * 1.06)
    else:
        whisper_acc = hnr_component

    if w2v2_score is not None:
        accuracy = _clamp_round(0.55 * w2v2_score + 0.45 * whisper_acc)
        gop_engine = "wav2vec2+whisper"
    else:
        accuracy = _clamp_round(0.75 * whisper_acc + 0.25 * hnr_component)
        gop_engine = "whisper_gop"

    # 2. Fluency score from speech rate, pause ratio, and longest pause
    longest_pause = max(pauses) if pauses else 0.0
    total_pause = sum(pauses)
    wpm = (word_count / dur * 60.0) if dur > 0 else 0.0
    phonation_ratio = min(1.0, spoken_dur / dur) if spoken_dur > 0 else min(1.0, prosody_metrics["voiced_ratio"] * 1.6)

    # Ideal IELTS conversational rate ~115-165 WPM
    if wpm <= 0:
        rate_score = 45.0
    elif wpm < 85:
        rate_score = 45.0 + (wpm / 85.0) * 30.0
    elif wpm <= 170:
        rate_score = 75.0 + min(25.0, (wpm - 85.0) / 85.0 * 25.0)
    else:
        rate_score = max(70.0, 96.0 - (wpm - 170.0) * 0.25)

    pause_penalty = min(35.0, (total_pause / max(1.0, dur)) * 60.0 + max(0.0, longest_pause - 1.0) * 10.0)
    fluency = _clamp_round(rate_score - pause_penalty)

    # 3. Prosody score from F0 semitone std & syllable energy dynamics
    f0_std_st = prosody_metrics["f0_std_semitones"]
    energy_std_db = prosody_metrics["energy_std_db"]
    if prosody_metrics["voiced_ratio"] < 0.05:
        prosody = 42.0
    else:
        # Expressive English speech typically has F0 std in ~2.0..5.5 semitones, energy std ~4..12 dB
        pitch_score = min(100.0, max(30.0, 32.0 + (f0_std_st / 4.2) * 65.0))
        stress_score = min(100.0, max(35.0, 38.0 + (energy_std_db / 9.0) * 60.0))
        prosody = _clamp_round(0.60 * pitch_score + 0.40 * stress_score)

    # 4. Map quantitative thresholds -> exact Knowledge Graph ErrorType IDs (kg/data/nodes.csv)
    detected_errors = []
    if accuracy < 65.0 or len(mispronounced_words) >= 2:
        detected_errors.append("ERR_MISPRONOUNCE")
    if prosody_metrics["voiced_ratio"] >= 0.05 and (f0_std_st < 1.6 or prosody < 62.0):
        detected_errors.append("ERR_MONOTONE")
    if prosody_metrics["voiced_ratio"] >= 0.05 and energy_std_db < 3.0:
        detected_errors.append("ERR_WORD_STRESS")
    if longest_pause >= 1.5 or fluency < 60.0:
        detected_errors.append("ERR_LONG_PAUSE")

    return {
        "pronunciation": {
            "accuracy": accuracy,
            "fluency": fluency,
            "completeness": None,
            "prosody": prosody,
            "source": "acoustic",
        },
        "acoustic_details": {
            "engine": f"{prosody_metrics['prosody_engine']}+{gop_engine}",
            "f0_mean_hz": prosody_metrics["f0_mean_hz"],
            "f0_std_semitones": f0_std_st,
            "energy_std_db": energy_std_db,
            "voiced_ratio": prosody_metrics["voiced_ratio"],
            "phonation_ratio": round(phonation_ratio, 3),
            "mispronounced_words": mispronounced_words,
            "detected_errors": detected_errors,
        },
    }


def acoustic_assess(_config: Any, samples: np.ndarray, words: Optional[Sequence[Any]] = None,
                    duration_sec: Optional[float] = None, transcript: str = "") -> Optional[dict]:
    """Provider hook for PronunciationScorer returning schema-compliant pronunciation dict."""
    result = compute_acoustic_assessment(
        samples, words=words, duration_sec=duration_sec, transcript=transcript
    )
    return result["pronunciation"] if result else None

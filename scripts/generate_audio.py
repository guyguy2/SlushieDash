#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Slushie Dash:
- 4 original 16-bit arcade music tracks peak-normalized to -6.0 dB:
  slush_title.wav (128 BPM retro boardwalk synth-brass & marimba)
  slush_rush_main.wav (142 BPM arcade slap-bass & lead synth)
  slush_rush_final10.wav (168 BPM urgent double-time arpeggio crunch)
  slush_jackpot_fanfare.wav (triumphant 16-bit brass & bell cascade)
- 20 punchy arcade SFX peak-normalized to -0.7 dB
- 1 seamless mechanical pour loop (slush_pour_loop.wav) peak-normalized to -4.0 dB
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
LOOP_PEAK = 10.0 ** (-4.0 / 20.0)  # ~0.6310 (-4.0 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def midi_to_hz(midi: int) -> float:
    return 440.0 * (2.0 ** ((midi - 69) / 12.0))


def sine_sweep(f_start: float, f_end: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    phase = (t * freq) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def pulse_sweep(f_start: float, f_end: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u)
    phase = np.cumsum(freq / SR) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def fm_brass(freq: float, dur_sec: float, brightness: float = 2.4) -> np.ndarray:
    t = t_axis(dur_sec)
    mod_env = np.exp(-t * 6.0) + 0.35
    mod = np.sin(2.0 * np.pi * freq * 1.0 * t) * brightness * mod_env
    return np.sin(2.0 * np.pi * freq * t + mod)


def fm_bell(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    mod = np.sin(2.0 * np.pi * freq * 3.5 * t) * 1.8 * np.exp(-t * 14.0)
    return np.sin(2.0 * np.pi * freq * t + mod) * np.exp(-t * 7.5)


def env_ad(n: int, attack_sec: float, decay_power: float = 1.6) -> np.ndarray:
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    a = max(1, int(round(attack_sec * SR)))
    a = min(a, n)
    out = np.ones(n, dtype=np.float64)
    out[:a] = np.linspace(0.0, 1.0, a, endpoint=False)
    if n > a:
        rem = np.linspace(1.0, 0.0, n - a)
        out[a:] = rem ** decay_power
    return out


def apply_ad(wave: np.ndarray, attack_sec: float, decay_power: float = 1.6) -> np.ndarray:
    return wave * env_ad(len(wave), attack_sec, decay_power)


def mix_at(buf: np.ndarray, clip: np.ndarray, start_sec: float, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf) or idx + len(clip) <= 0:
        return
    src_start = max(0, -idx)
    dst_start = max(0, idx)
    count = min(len(clip) - src_start, len(buf) - dst_start)
    if count > 0:
        buf[dst_start:dst_start + count] += clip[src_start:src_start + count] * gain


def write_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = np.nan_to_num(samples, nan=0.0, posinf=0.0, neginf=0.0).astype(np.float64)
    x = x - np.mean(x)
    peak = float(np.max(np.abs(x)))
    if peak > 1e-9:
        x = x * (target_peak / peak)
    pcm = np.clip(np.round(x * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def kick_drum(dur_sec: float = 0.14) -> np.ndarray:
    body = sine_sweep(165.0, 42.0, dur_sec)
    return body * env_ad(len(body), 0.002, 2.2)


def snare_drum(dur_sec: float = 0.12, seed: int = 101) -> np.ndarray:
    rng = np.random.default_rng(seed)
    n = int(round(dur_sec * SR))
    noise = bandpass(rng.uniform(-1.0, 1.0, n), 1200.0, 6200.0)
    tone = sine_sweep(210.0, 110.0, dur_sec)
    return (noise * 0.72 + tone * 0.28) * env_ad(n, 0.002, 2.4)


def hihat_closed(dur_sec: float = 0.045, seed: int = 202) -> np.ndarray:
    rng = np.random.default_rng(seed)
    n = int(round(dur_sec * SR))
    noise = highpass(rng.uniform(-1.0, 1.0, n), 5500.0)
    return noise * env_ad(n, 0.001, 3.0)


def build_music_tracks() -> None:
    # 1. slush_title.wav - 128 BPM upbeat retro boardwalk synth-brass & marimba groove (16 bars = 7.5s? 8 bars = 15s)
    bpm = 128.0
    step = 60.0 / bpm / 2.0  # 8th note
    total_steps = 64  # 8 bars
    dur = total_steps * step
    buf = np.zeros(int(round(dur * SR)), dtype=np.float64)

    chords = [
        (48, [60, 64, 67]),  # C
        (53, [65, 69, 72]),  # F
        (55, [67, 71, 74]),  # G
        (48, [60, 64, 67]),  # C
        (45, [57, 60, 64]),  # Am
        (50, [62, 65, 69]),  # Dm
        (55, [67, 71, 74]),  # G
        (48, [60, 64, 67]),  # C
    ]
    melody = [
        72, 0, 76, 79, 76, 0, 72, 74,
        77, 0, 76, 74, 72, 0, 69, 0,
        74, 0, 79, 77, 76, 74, 72, 74,
        76, 0, 79, 0, 84, 0, 79, 0,
        76, 72, 76, 81, 79, 0, 76, 0,
        74, 69, 74, 77, 76, 0, 74, 0,
        79, 76, 74, 72, 74, 76, 79, 74,
        72, 0, 76, 79, 84, 0, 0, 0,
    ]
    for s in range(total_steps):
        t0 = s * step
        bar = s // 8
        bass_midi, tri = chords[bar]
        if s % 4 == 0:
            mix_at(buf, kick_drum(0.13), t0, 0.55)
        if s % 4 == 2:
            mix_at(buf, snare_drum(0.10, seed=300 + s), t0, 0.35)
        if s % 2 == 1:
            mix_at(buf, hihat_closed(0.04, seed=400 + s), t0, 0.22)
        if s % 2 == 0:
            bm = bass_midi if (s % 4 == 0) else bass_midi + 7
            bwave = triangle_wave(midi_to_hz(bm - 12), step * 1.4) * env_ad(int(round(step * 1.4 * SR)), 0.005, 1.5)
            mix_at(buf, bwave, t0, 0.45)
        # Marimba chord arp
        arp_m = tri[s % 3]
        mar = fm_bell(midi_to_hz(arp_m), step * 0.9)
        mix_at(buf, mar, t0, 0.24)
        # Brass lead
        m = melody[s]
        if m > 0:
            lead = lowpass(fm_brass(midi_to_hz(m), step * 1.6, 2.0), 4200.0)
            lead *= env_ad(len(lead), 0.01, 1.4)
            mix_at(buf, lead, t0, 0.42)
    write_wav(os.path.join(MUSIC_DIR, "slush_title.wav"), buf, BGM_PEAK)

    # 2. slush_rush_main.wav - 142 BPM energetic slap-bass & lead synth loop
    bpm = 142.0
    step = 60.0 / bpm / 4.0  # 16th note
    total_steps = 128  # 8 bars
    dur = total_steps * step
    buf = np.zeros(int(round(dur * SR)), dtype=np.float64)
    prog = [48, 48, 51, 53, 55, 55, 51, 55]  # C minor / arcade Dorian energy
    lead_seq = [
        72, 0, 75, 0, 79, 0, 75, 72, 74, 0, 75, 79, 84, 0, 79, 0,
        77, 0, 75, 74, 72, 0, 70, 0, 72, 75, 79, 0, 82, 0, 79, 0,
        84, 0, 82, 79, 77, 0, 75, 0, 74, 75, 77, 79, 82, 0, 79, 0,
        75, 0, 74, 72, 70, 0, 72, 75, 79, 0, 84, 0, 87, 0, 84, 0,
    ]
    for s in range(total_steps):
        t0 = s * step
        bar = s // 16
        root = prog[bar]
        if s % 4 == 0:
            mix_at(buf, kick_drum(0.11), t0, 0.62)
        if s % 8 == 4:
            mix_at(buf, snare_drum(0.10, seed=500 + s), t0, 0.48)
        if s % 2 == 1:
            mix_at(buf, hihat_closed(0.035, seed=600 + s), t0, 0.25)
        # Slap bass on 16th groove
        if s % 2 == 0:
            note = root if (s % 4 == 0) else root + 12
            bass = lowpass(pulse_wave(midi_to_hz(note - 12), step * 1.4, 0.35), 1400.0)
            bass *= env_ad(len(bass), 0.004, 1.8)
            mix_at(buf, bass, t0, 0.48)
        lm = lead_seq[s % len(lead_seq)]
        if lm > 0:
            lead = lowpass(pulse_wave(midi_to_hz(lm), step * 1.8, 0.25), 5200.0)
            lead *= env_ad(len(lead), 0.005, 1.3)
            mix_at(buf, lead, t0, 0.36)
    write_wav(os.path.join(MUSIC_DIR, "slush_rush_main.wav"), buf, BGM_PEAK)

    # 3. slush_rush_final10.wav - 168 BPM urgent double-time arpeggio crunch
    bpm = 168.0
    step = 60.0 / bpm / 4.0
    total_steps = 64  # 4 fast bars looping tightly
    dur = total_steps * step
    buf = np.zeros(int(round(dur * SR)), dtype=np.float64)
    arp_chords = [
        [60, 63, 67, 72],
        [61, 65, 68, 73],
        [63, 67, 70, 75],
        [67, 71, 74, 79],
    ]
    for s in range(total_steps):
        t0 = s * step
        bar = s // 16
        ch = arp_chords[bar]
        if s % 2 == 0:
            mix_at(buf, kick_drum(0.09), t0, 0.60)
        if s % 4 == 2:
            mix_at(buf, snare_drum(0.08, seed=700 + s), t0, 0.50)
        mix_at(buf, hihat_closed(0.03, seed=800 + s), t0, 0.28)
        note = ch[s % 4] + (12 if (s % 8 >= 4) else 0)
        arp = pulse_wave(midi_to_hz(note), step * 0.9, 0.20) * env_ad(int(round(step * 0.9 * SR)), 0.002, 1.7)
        mix_at(buf, lowpass(arp, 5600.0), t0, 0.42)
        if s % 2 == 0:
            bs = pulse_wave(midi_to_hz(ch[0] - 24), step * 1.4, 0.45) * env_ad(int(round(step * 1.4 * SR)), 0.003, 1.8)
            mix_at(buf, lowpass(bs, 1600.0), t0, 0.48)
    write_wav(os.path.join(MUSIC_DIR, "slush_rush_final10.wav"), buf, BGM_PEAK)

    # 4. slush_jackpot_fanfare.wav - triumphant brass & bell cascade (3.6s)
    dur = 3.6
    buf = np.zeros(int(round(dur * SR)), dtype=np.float64)
    fanfare_notes = [
        (0.00, 60, 0.16), (0.14, 64, 0.16), (0.28, 67, 0.16), (0.42, 72, 0.35),
        (0.80, 67, 0.16), (0.96, 72, 0.16), (1.12, 76, 0.20), (1.35, 79, 0.55),
        (1.95, 72, 0.18), (2.12, 76, 0.18), (2.30, 79, 0.20), (2.52, 84, 0.95),
    ]
    for t0, midi, d in fanfare_notes:
        br = lowpass(fm_brass(midi_to_hz(midi), d, 2.8), 5400.0) * env_ad(int(round(d * SR)), 0.01, 1.2)
        bl = fm_bell(midi_to_hz(midi + 12), d * 1.3)
        mix_at(buf, br, t0, 0.55)
        mix_at(buf, bl, t0, 0.42)
    for k_t in (0.0, 0.42, 0.80, 1.35, 1.95, 2.52):
        mix_at(buf, kick_drum(0.14), k_t, 0.55)
        mix_at(buf, snare_drum(0.12, seed=900), k_t + 0.02, 0.35)
    write_wav(os.path.join(MUSIC_DIR, "slush_jackpot_fanfare.wav"), buf, BGM_PEAK)


def build_sfx() -> None:
    rng = np.random.default_rng(2026)

    # 1. lever_pull.wav - crisp mechanical clack down
    s1 = apply_ad(pulse_sweep(340.0, 150.0, 0.07, 0.35), 0.002, 2.5)
    s2 = apply_ad(bandpass(rng.uniform(-1.0, 1.0, int(round(0.04 * SR))), 900.0, 3200.0), 0.001, 2.8)
    b = np.zeros(int(round(0.08 * SR)))
    mix_at(b, s1, 0.0, 0.7)
    mix_at(b, s2, 0.0, 0.6)
    write_wav(os.path.join(SFX_DIR, "lever_pull.wav"), b, SFX_PEAK)

    # 2. lever_release.wav - snappy spring snap back
    s1 = apply_ad(sine_sweep(260.0, 520.0, 0.06), 0.002, 2.4)
    write_wav(os.path.join(SFX_DIR, "lever_release.wav"), s1, SFX_PEAK)

    # 3. cup_slide_in.wav - crisp plastic cup whoosh + tap
    n = int(round(0.14 * SR))
    whoosh = apply_ad(bandpass(rng.uniform(-1.0, 1.0, n), 600.0, 2800.0), 0.02, 2.2)
    tap = apply_ad(sine_sweep(300.0, 140.0, 0.045), 0.001, 2.5)
    b = np.zeros(n)
    mix_at(b, whoosh, 0.0, 0.6)
    mix_at(b, tap, 0.09, 0.8)
    write_wav(os.path.join(SFX_DIR, "cup_slide_in.wav"), b, SFX_PEAK)

    # 4. fill_zone_cue.wav - bright ascending harmonic chime when entering target band
    b = np.zeros(int(round(0.18 * SR)))
    mix_at(b, fm_bell(midi_to_hz(79), 0.16), 0.0, 0.7)
    mix_at(b, fm_bell(midi_to_hz(84), 0.14), 0.035, 0.8)
    write_wav(os.path.join(SFX_DIR, "fill_zone_cue.wav"), b, SFX_PEAK)

    # 5. underfill_bump.wav - quick double nudge tone
    b = np.zeros(int(round(0.18 * SR)))
    mix_at(b, apply_ad(triangle_wave(310.0, 0.06), 0.002, 2.0), 0.0, 0.8)
    mix_at(b, apply_ad(triangle_wave(260.0, 0.07), 0.002, 2.0), 0.07, 0.75)
    write_wav(os.path.join(SFX_DIR, "underfill_bump.wav"), b, SFX_PEAK)

    # 6. empty_drip_warn.wav - brisk grate hiss + buzz
    n = int(round(0.22 * SR))
    hiss = apply_ad(highpass(rng.uniform(-1.0, 1.0, n), 2400.0), 0.005, 2.0)
    buzz = apply_ad(pulse_wave(140.0, 0.16, 0.4), 0.003, 2.2)
    b = np.zeros(n)
    mix_at(b, hiss, 0.0, 0.55)
    mix_at(b, buzz, 0.0, 0.55)
    write_wav(os.path.join(SFX_DIR, "empty_drip_warn.wav"), b, SFX_PEAK)

    # 7. cup_served.wav - dome lid pop + cheerful two-note ding
    b = np.zeros(int(round(0.26 * SR)))
    pop = apply_ad(sine_sweep(280.0, 740.0, 0.06), 0.002, 2.4)
    mix_at(b, pop, 0.0, 0.7)
    mix_at(b, fm_bell(midi_to_hz(76), 0.16), 0.03, 0.75)
    mix_at(b, fm_bell(midi_to_hz(84), 0.18), 0.09, 0.85)
    write_wav(os.path.join(SFX_DIR, "cup_served.wav"), b, SFX_PEAK)

    # 8. perfect_dome_chime.wav - sparkling 3-note arpeggio burst
    b = np.zeros(int(round(0.38 * SR)))
    for idx, m in enumerate((76, 80, 83, 88)):
        mix_at(b, fm_bell(midi_to_hz(m), 0.24), idx * 0.045, 0.8)
    write_wav(os.path.join(SFX_DIR, "perfect_dome_chime.wav"), b, SFX_PEAK)

    # 9. combo_tier_up.wav - rising synth power chord
    b = np.zeros(int(round(0.35 * SR)))
    for idx, m in enumerate((60, 67, 72, 79)):
        w = apply_ad(fm_brass(midi_to_hz(m), 0.22, 2.5), 0.005, 1.5)
        mix_at(b, w, idx * 0.04, 0.65)
    write_wav(os.path.join(SFX_DIR, "combo_tier_up.wav"), b, SFX_PEAK)

    # 10. swirl_zip.wav - playful sideways rail zip sweep
    z = apply_ad(sine_sweep(420.0, 1260.0, 0.19), 0.01, 1.4)
    write_wav(os.path.join(SFX_DIR, "swirl_zip.wav"), z, SFX_PEAK)

    # 11. vip_cup_chime.wav - golden crown shimmer
    b = np.zeros(int(round(0.42 * SR)))
    for idx, m in enumerate((74, 78, 81, 86)):
        mix_at(b, fm_bell(midi_to_hz(m), 0.26), idx * 0.05, 0.85)
    write_wav(os.path.join(SFX_DIR, "vip_cup_chime.wav"), b, SFX_PEAK)

    # 12. lane_ready_ding.wav - soft high-clarity counter ping
    d = fm_bell(midi_to_hz(84), 0.14)
    write_wav(os.path.join(SFX_DIR, "lane_ready_ding.wav"), d, SFX_PEAK)

    # 13. ticket_clatter.wav - rapid redemption ticket rattle
    b = np.zeros(int(round(0.45 * SR)))
    for i in range(8):
        cl = apply_ad(bandpass(rng.uniform(-1.0, 1.0, int(round(0.03 * SR))), 1800.0, 5200.0), 0.001, 2.6)
        tk = fm_bell(midi_to_hz(79 + (i % 3) * 2), 0.05)
        mix_at(b, cl, i * 0.048, 0.7)
        mix_at(b, tk, i * 0.048, 0.5)
    write_wav(os.path.join(SFX_DIR, "ticket_clatter.wav"), b, SFX_PEAK)

    # 14. overflow_splat.wav - wet slush splat + low buzzer
    n = int(round(0.32 * SR))
    splat = apply_ad(lowpass(rng.uniform(-1.0, 1.0, n), 1800.0), 0.004, 1.8)
    drop = apply_ad(sine_sweep(240.0, 75.0, 0.26), 0.003, 1.8)
    b = np.zeros(n)
    mix_at(b, splat, 0.0, 0.7)
    mix_at(b, drop, 0.0, 0.75)
    write_wav(os.path.join(SFX_DIR, "overflow_splat.wav"), b, SFX_PEAK)

    # 15. sponge_wipe.wav - double squeaky sponge scrub
    b = np.zeros(int(round(0.28 * SR)))
    w1 = apply_ad(sine_sweep(650.0, 1100.0, 0.09), 0.01, 1.8)
    w2 = apply_ad(sine_sweep(980.0, 620.0, 0.09), 0.01, 1.8)
    mix_at(b, w1, 0.0, 0.65)
    mix_at(b, w2, 0.12, 0.65)
    write_wav(os.path.join(SFX_DIR, "sponge_wipe.wav"), b, SFX_PEAK)

    # 16. countdown_beep.wav - 3-2-1 arcade tone
    be = apply_ad(pulse_wave(midi_to_hz(69), 0.18, 0.35), 0.004, 1.7)
    write_wav(os.path.join(SFX_DIR, "countdown_beep.wav"), lowpass(be, 3600.0), SFX_PEAK)

    # 17. countdown_go.wav - bright GO! fanfare stab
    b = np.zeros(int(round(0.32 * SR)))
    for m in (69, 73, 76, 81):
        mix_at(b, apply_ad(fm_brass(midi_to_hz(m), 0.28, 2.4), 0.005, 1.3), 0.0, 0.6)
    write_wav(os.path.join(SFX_DIR, "countdown_go.wav"), b, SFX_PEAK)

    # 18. clock_urgent_tick.wav - crisp high woodblock tick
    tk = apply_ad(sine_sweep(1350.0, 880.0, 0.05), 0.001, 3.0)
    write_wav(os.path.join(SFX_DIR, "clock_urgent_tick.wav"), tk, SFX_PEAK)

    # 19. shift_complete.wav - cheerful 4-note level-clear chime
    b = np.zeros(int(round(0.65 * SR)))
    for idx, m in enumerate((67, 72, 76, 79, 84)):
        mix_at(b, fm_bell(midi_to_hz(m), 0.28), idx * 0.08, 0.75)
    write_wav(os.path.join(SFX_DIR, "shift_complete.wav"), b, SFX_PEAK)

    # 20. ui_click.wav - clean tactile arcade button click
    ck = apply_ad(sine_sweep(980.0, 460.0, 0.04), 0.001, 2.8)
    write_wav(os.path.join(SFX_DIR, "ui_click.wav"), ck, SFX_PEAK)

    # 21. slush_pour_loop.wav - seamless crushed-ice fizz + dispenser motor churn (-4.0 dB)
    loop_dur = 1.0
    n_loop = int(round(loop_dur * SR))
    t = np.arange(n_loop, dtype=np.float64) / SR
    raw_noise = rng.uniform(-1.0, 1.0, n_loop + SR // 2)
    fizz = bandpass(raw_noise, 1400.0, 5600.0)[:n_loop]
    shimmer = np.sin(2.0 * np.pi * 110.0 * t) * 0.22 + np.sin(2.0 * np.pi * 220.0 * t) * 0.14
    lfo = 0.85 + 0.15 * np.sin(2.0 * np.pi * 6.0 * t)
    combined = (fizz * 0.72 + shimmer) * lfo
    # Crossfade edges over 40ms for click-free seamless looping
    xfade = int(round(0.04 * SR))
    fade_in = np.linspace(0.0, 1.0, xfade)
    fade_out = 1.0 - fade_in
    head = combined[:xfade] * fade_in + combined[-xfade:] * fade_out
    combined[:xfade] = head
    combined = combined[:-xfade]
    write_wav(os.path.join(SFX_DIR, "slush_pour_loop.wav"), combined, LOOP_PEAK)


def main() -> None:
    print("Generating Slushie Dash music tracks...")
    build_music_tracks()
    print("Generating Slushie Dash SFX & pour loop...")
    build_sfx()
    print("Done.")


if __name__ == "__main__":
    main()

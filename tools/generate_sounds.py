#!/usr/bin/env python3
"""Synthesizes the game's short sound effects into app/src/main/res/raw/.

All sounds are generated from simple waveforms, so there are no third-party
audio licensing concerns. Re-run after tweaking:  python3 tools/generate_sounds.py
"""
import math
import os
import struct
import wave

RATE = 22050
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")


def tone(freq, dur, vol=0.5, shape="sine", attack=0.005, decay=6.0, freq_end=None):
    n = int(RATE * dur)
    out = []
    phase = 0.0
    for i in range(n):
        t = i / RATE
        f = freq if freq_end is None else freq + (freq_end - freq) * (i / n)
        phase += 2 * math.pi * f / RATE
        if shape == "sine":
            s = math.sin(phase)
        elif shape == "tri":
            s = 2 / math.pi * math.asin(math.sin(phase))
        else:  # soft square
            s = math.tanh(3 * math.sin(phase))
        # add a gentle octave overtone for "bell" character
        s = 0.8 * s + 0.2 * math.sin(2 * phase)
        env = min(1.0, t / attack) * math.exp(-decay * t)
        out.append(s * env * vol)
    return out


def silence(dur):
    return [0.0] * int(RATE * dur)


def mix(*tracks):
    length = max(len(t) for t in tracks)
    return [sum(t[i] for t in tracks if i < len(t)) for i in range(length)]


def seq(*parts):
    out = []
    for p in parts:
        out.extend(p)
    return out


def offset(samples, dur):
    return silence(dur) + samples


def write(name, samples):
    peak = max(1e-9, max(abs(s) for s in samples))
    gain = min(1.0, 0.9 / peak)
    # short fade-out to avoid clicks
    fade = int(RATE * 0.01)
    for i in range(fade):
        samples[-1 - i] *= i / fade
    path = os.path.join(OUT, name + ".wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(s * gain * 32767)) for s in samples))
    print(f"wrote {path} ({len(samples) / RATE:.2f}s)")


def main():
    os.makedirs(OUT, exist_ok=True)
    C5, E5, G5, C6, E6, G6 = 523.25, 659.25, 783.99, 1046.5, 1318.5, 1568.0
    write("sfx_tap", tone(900, 0.06, 0.4, decay=60))
    write("sfx_tick", tone(1600, 0.045, 0.35, shape="tri", decay=90))
    write("sfx_correct", mix(tone(E6, 0.35, 0.45, decay=10), offset(tone(G6, 0.3, 0.45, decay=10), 0.08)))
    write("sfx_wrong", mix(tone(330, 0.18, 0.5, shape="square", decay=14),
                           offset(tone(220, 0.22, 0.5, shape="square", decay=12), 0.1)))
    write("sfx_win", mix(tone(C5, 0.6, 0.3, decay=5), offset(tone(E5, 0.55, 0.3, decay=5), 0.09),
                         offset(tone(G5, 0.5, 0.3, decay=5), 0.18), offset(tone(C6, 0.55, 0.35, decay=4), 0.27)))
    write("sfx_hint", tone(700, 0.3, 0.4, decay=8, freq_end=1500))


if __name__ == "__main__":
    main()

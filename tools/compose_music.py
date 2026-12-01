"""
Door Surf - "Door Ride" (música original, 120 BPM, Lá menor).
Electro-pop animado no estilo dos edits de Minecraft de 2011: bumbo marcado,
baixo funky sincopado, acordes em contratempo e um lead quadrado chiclete.

Uso:  python tools/compose_music.py   (precisa de numpy + soundfile)
Gera: src/main/resources/assets/doorsurf/sounds/music/door_ride.ogg
"""
import os
import numpy as np
import soundfile as sf

SR = 44100
BPM = 120
STEP = 60 / BPM / 4            # duração de uma semicolcheia (s)
BAR = STEP * 16
BARS = 32
LENGTH = int(BARS * BAR * SR)
rng = np.random.default_rng(2011)

L = np.zeros(LENGTH)
R = np.zeros(LENGTH)


def midi_hz(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def add(sig, start_s, gain=1.0, pan=0.0):
    i = int(start_s * SR)
    if i >= LENGTH:
        return
    sig = sig[: LENGTH - i]
    L[i:i + len(sig)] += sig * gain * np.sqrt(0.5 * (1 - pan))
    R[i:i + len(sig)] += sig * gain * np.sqrt(0.5 * (1 + pan))


def env_adsr(n, a=0.005, d=0.08, s=0.6, r=0.05):
    t = np.arange(n) / SR
    dur = n / SR
    e = np.where(t < a, t / a, s + (1 - s) * np.exp(-(t - a) / max(d, 1e-4)))
    rel_start = max(dur - r, 0)
    e = e * np.clip((dur - t) / r, 0, 1) if r > 0 else e
    return e


# ------------------------------------------------------------------ instrumentos

def kick():
    n = int(0.32 * SR)
    t = np.arange(n) / SR
    f = 45 + 110 * np.exp(-t * 28)
    ph = 2 * np.pi * np.cumsum(f) / SR
    body = np.sin(ph) * np.exp(-t * 9)
    click = rng.standard_normal(n) * np.exp(-t * 400) * 0.3
    return np.tanh((body + click) * 1.6)


def clap():
    n = int(0.22 * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    noise = np.diff(noise, prepend=0)            # agudiza (passa-alta simples)
    env = np.exp(-t * 22)
    for off in (0.0, 0.011, 0.022):              # "palmas" múltiplas
        k = int(off * SR)
        env[k:] += 0.6 * np.exp(-(t[: n - k]) * 90)
    return noise * env * 0.35


def hat(open_=False):
    n = int((0.18 if open_ else 0.045) * SR)
    t = np.arange(n) / SR
    noise = np.diff(np.diff(rng.standard_normal(n), prepend=0), prepend=0)
    return noise * np.exp(-t * (18 if open_ else 90)) * 0.12


def saw(freq, n, harmonics=24, bright=None):
    t = np.arange(n) / SR
    out = np.zeros(n)
    for k in range(1, harmonics + 1):
        if freq * k > SR / 2.2:
            break
        amp = 1.0 / k
        if bright is not None:
            amp = amp * np.clip(bright * harmonics / k, 0, 1)
        out += amp * np.sin(2 * np.pi * freq * k * t)
    return out


def square(freq, n, vib=0.0):
    t = np.arange(n) / SR
    f = freq * (1 + vib * np.sin(2 * np.pi * 5.5 * t) * np.clip(t / 0.15, 0, 1))
    ph = 2 * np.pi * np.cumsum(f) / SR
    out = np.zeros(n)
    for k in range(1, 16, 2):
        if freq * k > SR / 2.2:
            break
        out += np.sin(k * ph) / k
    return out


def bass_note(midi, steps):
    n = int(steps * STEP * SR)
    t = np.arange(n) / SR
    bright = 0.15 + 0.6 * np.exp(-t * 14)        # "filtro" que fecha rápido = baixo funky
    s = saw(midi_hz(midi), n, harmonics=20, bright=bright)
    s += 0.6 * np.sin(2 * np.pi * midi_hz(midi - 12) * t)   # sub
    return np.tanh(s * 1.3) * env_adsr(n, 0.003, 0.12, 0.55, 0.02)


def stab(midis, steps):
    n = int(steps * STEP * SR)
    t = np.arange(n) / SR
    l = np.zeros(n)
    r = np.zeros(n)
    bright = 0.25 + 0.5 * np.exp(-t * 10)
    for m in midis:
        f = midi_hz(m)
        l += saw(f * 0.997, n, 18, bright)
        r += saw(f * 1.003, n, 18, bright)
    e = env_adsr(n, 0.004, 0.09, 0.35, 0.03)
    return l * e, r * e


def lead_note(midi, steps):
    n = int(steps * STEP * SR)
    s = square(midi_hz(midi), n, vib=0.006)
    s += 0.35 * square(midi_hz(midi + 12), n, vib=0.006)   # brilho de oitava
    return s * env_adsr(n, 0.004, 0.15, 0.7, 0.03)


def pluck(midi, steps):
    n = int(steps * STEP * SR)
    t = np.arange(n) / SR
    s = square(midi_hz(midi), n) * np.exp(-t * 16)
    return s


# -------------------------------------------------------------------- partitura
# Progressão Am - F - C - G (1 compasso cada)
ROOTS = [45, 41, 48, 43]
CHORDS = [[57, 60, 64], [57, 60, 65], [55, 60, 64], [55, 59, 62]]

# Gancho do lead: (passo inicial, duração em passos, nota MIDI) por compasso
HOOK = [
    [(0, 2, 76), (3, 1, 76), (4, 2, 74), (6, 2, 72), (8, 2, 74), (10, 4, 76), (14, 2, 69)],
    [(0, 2, 72), (3, 1, 72), (4, 2, 69), (6, 2, 72), (8, 3, 77), (11, 1, 76), (12, 4, 74)],
    [(0, 2, 76), (3, 1, 76), (4, 2, 79), (6, 2, 76), (8, 2, 74), (10, 2, 72), (12, 2, 74), (14, 2, 76)],
    [(0, 3, 74), (3, 1, 71), (4, 4, 67), (10, 2, 71), (12, 2, 74), (14, 2, 79)],
]
HOOK_END = [(0, 2, 67), (2, 2, 71), (4, 4, 74), (8, 8, 76)]   # final da 2ª volta

BASS_PATTERN = [(0, 2, 0), (3, 1, 0), (6, 1, 0), (7, 1, 12), (8, 2, 0), (10, 1, 0), (11, 1, 12), (14, 2, 7)]


def bar_time(b, step=0):
    return b * BAR + step * STEP


K, C = kick(), clap()
H, HO = hat(), hat(True)

for b in range(BARS):
    chord_i = b % 4
    root = ROOTS[chord_i]
    section = ("intro" if b < 4 else "hook" if b < 12 else "verse" if b < 20
               else "hook2" if b < 28 else "break")
    is_build = b == BARS - 1

    # Bateria
    if section != "break" or b < BARS - 2:
        for beat in range(4):
            if not (section == "break" and beat > 1 and b == BARS - 3):
                add(K, bar_time(b, beat * 4), 0.9)
    if section not in ("intro",):
        for beat in (1, 3):
            add(C, bar_time(b, beat * 4), 0.8, pan=0.05)
    for s in range(16):
        if s % 4 == 2:
            add(HO if (section in ("hook", "hook2") and s == 14) else H, bar_time(b, s), 1.0, pan=0.3)
        elif section in ("verse", "hook2") and s % 2 == 1:
            add(H, bar_time(b, s), 0.5, pan=-0.3)
    if is_build:   # virada de caixa crescendo para voltar ao início
        for s in range(16):
            add(C, bar_time(b, s), 0.25 + 0.5 * s / 15)

    # Baixo (no intro o "filtro" abre aos poucos via ganho)
    if section != "break" or b < BARS - 1:
        g = 0.45 if section != "intro" else 0.25 + 0.05 * b
        for st, ln, iv in BASS_PATTERN:
            add(bass_note(root + iv, ln), bar_time(b, st), g)

    # Acordes em contratempo
    if section != "intro":
        for st in (2, 6, 10, 14):
            l, r = stab(CHORDS[chord_i], 1.5)
            add(l, bar_time(b, st), 0.10, pan=-0.6)
            add(r, bar_time(b, st), 0.10, pan=0.6)

    # Lead
    if section in ("hook", "hook2"):
        notes = HOOK[chord_i]
        if chord_i == 3 and (b // 4) % 2 == 1:
            notes = HOOK_END
        for st, ln, m in notes:
            add(lead_note(m, ln), bar_time(b, st), 0.13, pan=-0.1)
            if section == "hook2":   # dobra uma oitava acima
                add(lead_note(m + 12, ln), bar_time(b, st), 0.05, pan=0.25)
    elif section == "verse":
        tones = CHORDS[chord_i] + [CHORDS[chord_i][0] + 12]
        for s in range(16):
            m = tones[[0, 1, 2, 3, 2, 1, 0, 1][s % 8]] + 12
            add(pluck(m, 1.2), bar_time(b, s), 0.09, pan=(0.4 if s % 2 else -0.4))
    elif section == "break":
        for st, ln, m in HOOK[chord_i]:
            add(pluck(m, ln + 1), bar_time(b, st), 0.12)

# Sidechain: abaixa tudo que não é bumbo logo após cada tempo (o "bombeado" clássico)
t = np.arange(LENGTH) / SR
phase = (t % (STEP * 4)) / (STEP * 4)
duck = 0.55 + 0.45 * np.clip(phase / 0.35, 0, 1)
kick_track = np.zeros(LENGTH)
for b in range(BARS - 2):
    for beat in range(4):
        i = int(bar_time(b, beat * 4) * SR)
        seg = K[: LENGTH - i] * 0.9
        kick_track[i:i + len(seg)] += seg * np.sqrt(0.5)
L = (L - kick_track) * duck + kick_track
R = (R - kick_track) * duck + kick_track

# Master: soft clip + normaliza; crossfade curto no loop
mix = np.stack([L, R], axis=1)
mix = np.tanh(mix * 1.4)
mix /= np.max(np.abs(mix)) / 0.92
fade = int(0.004 * SR)
mix[:fade] *= np.linspace(0, 1, fade)[:, None]
mix[-fade:] *= np.linspace(1, 0, fade)[:, None]

out = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources",
                   "assets", "doorsurf", "sounds", "music", "door_ride.ogg")
os.makedirs(os.path.dirname(out), exist_ok=True)
# grava em blocos (o encoder Vorbis do libsndfile estoura a pilha com blocos grandes no Windows)
with sf.SoundFile(out, "w", SR, 2, format="OGG", subtype="VORBIS") as f:
    data = mix.astype(np.float32)
    for i in range(0, len(data), 4096):
        f.write(data[i:i + 4096])
print("ok", os.path.abspath(out), f"{LENGTH / SR:.1f}s")

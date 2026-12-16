#!/usr/bin/env python3
"""
Genera los efectos de sonido originales del minijuego "Caza-anuncios" (WAV mono 16 bits, 22050 Hz)
en app/src/main/res/raw. Son síntesis simples (senoidales, cuadradas y barridos), sin material de terceros.

    python3 tools/generate_game_sounds.py
"""
import math
import random
import struct
import wave
from pathlib import Path

SAMPLE_RATE = 22050
OUTPUT_DIRECTORY = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"


def envelope(position, total, attack=0.005):
    """Ataque rápido y caída exponencial para que el sonido no haga 'clic'."""
    seconds = position / SAMPLE_RATE
    if seconds < attack:
        return seconds / attack
    return math.exp(-5.0 * position / total)


def sweep(start_hz, end_hz, seconds, wave_shape="sine", volume=0.6):
    """Barrido de frecuencia de start_hz a end_hz."""
    total = int(SAMPLE_RATE * seconds)
    samples = []
    phase = 0.0
    for position in range(total):
        progress = position / total
        frequency = start_hz + (end_hz - start_hz) * progress
        phase += 2 * math.pi * frequency / SAMPLE_RATE
        value = math.sin(phase)
        if wave_shape == "square":
            value = 1.0 if value >= 0 else -1.0
            value *= 0.5
        samples.append(value * envelope(position, total) * volume)
    return samples


def notes(frequencies, note_seconds, volume=0.5):
    """Secuencia de notas cortas (arpegio)."""
    samples = []
    for frequency in frequencies:
        samples.extend(sweep(frequency, frequency, note_seconds, volume=volume))
    return samples


def glitch(seconds=0.28, volume=0.45):
    """Ráfagas cuadradas de frecuencia aleatoria, como una interferencia digital."""
    generator = random.Random(7)
    samples = []
    while len(samples) < SAMPLE_RATE * seconds:
        samples.extend(sweep(generator.uniform(200, 1400), generator.uniform(200, 1400), 0.025, "square", volume))
    return samples


def write_wave(file_name, samples):
    """Guarda las muestras (-1..1) como WAV PCM 16 bits."""
    with wave.open(str(OUTPUT_DIRECTORY / file_name), "wb") as output:
        output.setnchannels(1)
        output.setsampwidth(2)
        output.setframerate(SAMPLE_RATE)
        frames = b"".join(struct.pack("<h", int(max(-1.0, min(1.0, value)) * 32767)) for value in samples)
        output.writeframes(frames)


def generate_all():
    """Crea todos los efectos del juego."""
    OUTPUT_DIRECTORY.mkdir(parents=True, exist_ok=True)
    write_wave("game_pop.wav", sweep(700, 1500, 0.07))
    write_wave("game_bonus.wav", notes([880, 1109, 1319, 1760], 0.055))
    write_wave("game_bad.wav", sweep(180, 90, 0.25, "square", 0.55))
    write_wave("game_glitch.wav", glitch())
    write_wave("game_life.wav", notes([660, 990], 0.08))
    write_wave("game_lose.wav", sweep(420, 120, 0.3, "sine", 0.7))
    write_wave("game_over.wav", notes([523, 392, 330, 262], 0.12, 0.55))
    print("Sonidos generados en", OUTPUT_DIRECTORY)


if __name__ == "__main__":
    generate_all()

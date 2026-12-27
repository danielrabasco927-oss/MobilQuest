package com.mobilequest.core;

import java.util.Random;

/** "Dianas": juego propio dentro de VR. 30 segundos acertando dianas. */
public final class TargetGame {
    public static final long LENGTH = 30000;
    private final Random random;
    public boolean playing;
    public int score, best, shot;
    public float azimuthDeg, y;
    private long end;

    public TargetGame(long seed) { random = new Random(seed); }

    public void start(long now) { playing = true; score = 0; end = now + LENGTH; next(); }

    public void hit(long now) {
        if (!playing || now >= end) return;
        score++;
        next();
    }

    /** true al terminar la partida (una sola vez). */
    public boolean update(long now) {
        if (!playing || now < end) return false;
        playing = false;
        best = Math.max(best, score);
        return true;
    }

    public int secondsLeft(long now) { return playing ? (int) Math.max(0, (end - now + 999) / 1000) : 0; }

    private void next() {
        float previous = azimuthDeg;
        shot++;
        do azimuthDeg = random.nextFloat() * 90 - 45; while (Math.abs(azimuthDeg - previous) < 15);
        y = random.nextFloat() * 1.3f - .6f;
    }
}

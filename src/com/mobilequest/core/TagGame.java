package com.mobilequest.core;

import java.util.Random;

/** "Pilla-bots": persigue a los robots por una arena y tocalos (metros). */
public final class TagGame {
    public static final float RADIUS = 9;
    public static final int BOTS = 4;
    public final float[] bx = new float[BOTS], bz = new float[BOTS];
    private final float[] heading = new float[BOTS];
    private final Random random;
    public float x, z, timeLeft;
    public int score, best;

    /** Bot rival: compite contigo cuando faltan personas. */
    public static final class Rival {
        public float x, z;
        public int score;
    }
    public final java.util.List<Rival> rivals = new java.util.ArrayList<Rival>();
    public int hostScore;
    /** Invitado: la partida la simula el anfitrion. */
    public boolean remote;

    /** Deja tantos rivales como huecos libres haya (2 menos las otras personas). */
    public void fillRivals(int otherPeople) {
        int want = Math.max(0, 2 - otherPeople);
        while (rivals.size() > want) rivals.remove(rivals.size() - 1);
        while (rivals.size() < want) {
            Rival r = new Rival();
            r.x = rivals.size() == 0 ? -6 : 6;
            rivals.add(r);
        }
    }

    public int bestRival() {
        int b = 0;
        for (Rival r : rivals) b = Math.max(b, r.score);
        return b;
    }

    /** Alguien en (px,pz) pilla al primer robot que toque. */
    public boolean tagAt(float px, float pz) {
        if (timeLeft <= 0) return false;
        for (int i = 0; i < BOTS; i++)
            if (Math.hypot(bx[i] - px, bz[i] - pz) < .8f) { respawn(i); return true; }
        return false;
    }

    private void moveRivals(float dt) {
        for (Rival r : rivals) {
            int near = 0;
            for (int i = 1; i < BOTS; i++)
                if (Math.hypot(bx[i] - r.x, bz[i] - r.z) < Math.hypot(bx[near] - r.x, bz[near] - r.z)) near = i;
            float dx = bx[near] - r.x, dz = bz[near] - r.z, d = (float) Math.hypot(dx, dz);
            if (d > .01f) { r.x += dx / d * 1.6f * dt; r.z += dz / d * 1.6f * dt; }
            if (tagAt(r.x, r.z)) r.score++;
        }
    }

    public TagGame(long seed) { random = new Random(seed); start(); }

    public void start() {
        x = z = 0;
        score = 0;
        timeLeft = 60;
        for (Rival r : rivals) r.score = 0;
        for (int i = 0; i < BOTS; i++) respawn(i);
    }

    public boolean playing() { return timeLeft > 0; }

    private void respawn(int i) {
        for (int n = 0; n < 40; n++) {
            double a = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * 4;
            bx[i] = (float) (Math.cos(a) * r);
            bz[i] = (float) (Math.sin(a) * r);
            if (Math.hypot(bx[i] - x, bz[i] - z) > 4) break;
        }
        heading[i] = random.nextFloat() * 6.28f;
    }

    public void move(float dx, float dz) {
        x += dx;
        z += dz;
        float d = (float) Math.hypot(x, z);
        if (d > RADIUS - .4f) { x *= (RADIUS - .4f) / d; z *= (RADIUS - .4f) / d; }
    }

    /** true si cambia el marcador o termina la partida. */
    public boolean update(float dt) {
        if (remote || timeLeft <= 0) return false;
        int before = bestRival();
        moveRivals(dt);
        timeLeft = Math.max(0, timeLeft - dt);
        boolean changed = timeLeft == 0 || before != bestRival();
        for (int i = 0; i < BOTS; i++) {
            float ax = bx[i] - x, az = bz[i] - z, d = (float) Math.hypot(ax, az);
            if (d < .8f) { score++; respawn(i); changed = true; continue; }
            // Huye si estas cerca; si no, pasea. Cerca del borde vuelve hacia dentro.
            if (d < 4) heading[i] = (float) Math.atan2(az, ax);
            else heading[i] += (random.nextFloat() - .5f) * dt * 4;
            if (Math.hypot(bx[i], bz[i]) > RADIUS - 1.5f)
                heading[i] = (float) Math.atan2(-bz[i] + ax * .5f, -bx[i] - az * .5f);
            float speed = d < 4 ? 1.7f : .8f;
            bx[i] += Math.cos(heading[i]) * speed * dt;
            bz[i] += Math.sin(heading[i]) * speed * dt;
        }
        if (changed && timeLeft == 0) best = Math.max(best, score);
        return changed;
    }
}

package com.mobilequest.core;

/** Filtro "1 euro": quita el temblor con la mano quieta sin retrasar los movimientos rapidos. */
public final class OneEuro {
    private final float minCutoff, beta;
    private float value, speed;
    private boolean ready;

    public OneEuro(float minCutoff, float beta) { this.minCutoff = minCutoff; this.beta = beta; }

    public void reset() { ready = false; }

    public float filter(float v, float dt) {
        if (!ready || dt <= 0) {
            if (!ready) { value = v; speed = 0; ready = true; }
            return value;
        }
        speed += alpha(1, dt) * ((v - value) / dt - speed);
        value += alpha(minCutoff + beta * Math.abs(speed), dt) * (v - value);
        return value;
    }

    private static float alpha(float cutoff, float dt) {
        float tau = (float) (1 / (2 * Math.PI * cutoff));
        return 1 / (1 + tau / dt);
    }
}

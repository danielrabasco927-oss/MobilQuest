package com.mobilequest.core;

/** Gestos a partir de los 21 puntos de MediaPipe (x,y normalizados a la imagen). */
public final class HandGestures {
    public static final int NONE = 0, PINCH = 1, FIST = 2;
    private static final float FIST_HOLD = .5f, PINCH_HOLD = .08f;

    private boolean pinching, fist, pinchDone, fistDone;
    private float pinchTime, fistTime;
    /** Punto de apuntado suavizado, 0..1 de la imagen. */
    public float x = .5f, y = .5f;
    private boolean tracking;

    public boolean pinching() { return pinching; }
    /** Separacion maxima (en palmas) para considerar pinza. */
    public float threshold = .32f;
    public boolean fist() { return fist; }

    private final OneEuro fx = new OneEuro(1.2f, 6f), fy = new OneEuro(1.2f, 6f);
    private float tx, ty, sinceSample, openTime;

    public void lost() {
        pinching = fist = pinchDone = fistDone = tracking = false;
        pinchTime = fistTime = openTime = sinceSample = 0;
        fx.reset();
        fy.reset();
    }

    public int update(float[] pts, float aspect, float dt) { return update(pts, aspect, dt, true); }

    /**
     * pts: x,y,z de los 21 puntos; aspect: ancho/alto de la imagen; fresh: es una muestra
     * nueva de la camara (se dibuja mas veces de las que se detecta). Devuelve el gesto recien hecho.
     */
    public int update(float[] pts, float aspect, float dt, boolean fresh) {
        sinceSample += dt;
        if (fresh) {
            float palm = Math.max(1e-4f, dist(pts, 0, 9, aspect));
            int curled = 0;
            for (int tip = 8; tip <= 20; tip += 4)
                if (dist(pts, 0, tip, aspect) < dist(pts, 0, tip - 2, aspect)) curled++;
            fist = curled == 4;
            if (curled < 3) openTime += sinceSample; else openTime = 0;
            // Distancia en 3D: evita pinzas falsas al ver la mano de lado.
            float gap = dist(pts, 4, 8, aspect) / palm;
            pinching = !fist && gap < (pinching ? threshold + .2f : threshold);
            if (gap > threshold + .2f) pinchDone = false;

            // Se apunta con el nudillo del indice: apenas se mueve al hacer la pinza.
            if (!fist) {
                float rx = fx.filter(pts[15], sinceSample), ry = fy.filter(pts[16], sinceSample);
                // Durante la pinza se ignoran los movimientos pequenos.
                if (!pinching || Math.hypot(rx - tx, ry - ty) > .025f) { tx = rx; ty = ry; }
            }
            sinceSample = 0;
        }
        if (!tracking && !fist) { x = tx; y = ty; tracking = true; }
        float k = Math.min(1, dt * 18); // interpola entre muestras
        x += (tx - x) * k;
        y += (ty - y) * k;

        if (fist) {
            fistTime += dt;
            if (!fistDone && fistTime >= FIST_HOLD) { fistDone = true; return FIST; }
        } else if (openTime > .15f) { fistTime = 0; fistDone = false; }

        if (pinching) {
            pinchTime += dt;
            if (!pinchDone && pinchTime >= PINCH_HOLD) { pinchDone = true; return PINCH; }
        } else pinchTime = 0;
        return NONE;
    }

    private static float dist(float[] p, int i, int j, float aspect) {
        float dx = (p[3 * i] - p[3 * j]) * aspect, dy = p[3 * i + 1] - p[3 * j + 1];
        float dz = (p[3 * i + 2] - p[3 * j + 2]) * aspect;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Punto de la imagen -> direccion en espacio de camara (-Z al frente). hfov: campo
     * horizontal supuesto de la camara; gain amplia el alcance para no estirar el brazo.
     */
    public static void ray(float x, float y, float aspect, float hfovDeg, float gain, float[] out) {
        float t = (float) Math.tan(Math.toRadians(hfovDeg / 2)) * gain;
        float cx = (x - .5f) * 2 * t, cy = (.5f - y) * 2 * t / aspect;
        float n = (float) Math.sqrt(cx * cx + cy * cy + 1);
        out[0] = cx / n; out[1] = cy / n; out[2] = -1 / n;
    }
}

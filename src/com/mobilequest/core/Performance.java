package com.mobilequest.core;

/** Mide FPS y, en modo automatico, decide cuando bajar o subir la calidad. */
public final class Performance {
    private float time, goodTime, badTime;
    private int frames;
    public int fps;
    public int level = 1; // 0 rendimiento, 1 equilibrado, 2 calidad

    /** target: FPS deseados. Devuelve true si cambia el nivel. */
    public boolean frame(float dt, int target) {
        time += dt;
        frames++;
        if (time < 1) return false;
        fps = Math.round(frames / time);
        float span = time;
        time = 0;
        frames = 0;
        badTime = fps < target * .75f ? badTime + span : 0;
        goodTime = fps >= target * .95f ? goodTime + span : 0;
        if (badTime >= 4 && level > 0) { level--; badTime = goodTime = 0; return true; }
        // Subir solo tras mucho rato estable, para no oscilar.
        if (goodTime >= 45 && level < 2) { level++; badTime = goodTime = 0; return true; }
        return false;
    }
}

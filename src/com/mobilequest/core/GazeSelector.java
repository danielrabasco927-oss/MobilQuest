package com.mobilequest.core;

/** Seleccion por mirada: mantener la vista activa; tras activar hay que apartarla. */
public final class GazeSelector {
    private static final float REARM_COS = (float) Math.cos(Math.toRadians(6));
    private Panel target;
    private float held;
    private boolean locked;
    private String lockedKey;
    private float lx, ly, lz, ax, ay, az;
    private static final float STILL_COS = (float) Math.cos(Math.toRadians(2.5));

    public Panel target() { return target; }
    public float progress(float dwell) { return locked ? 0 : Math.min(1, held / dwell); }

    /** El mismo boton redibujado: no reiniciar la cuenta. */
    public void retarget(Panel p) { target = p; }

    /** Devuelve el panel activado en este fotograma, o null. */
    public Panel update(Panel hit, float dx, float dy, float dz, float dt, float dwell) {
        // En el teclado basta pasar a otra tecla: estan a menos de 6 grados.
        if (locked && lockedKey != null && hit != null && hit.id.startsWith("k") && !hit.id.equals(lockedKey))
            locked = false;
        if (locked && (hit == null || dx * lx + dy * ly + dz * lz < REARM_COS)) locked = false;
        if (hit != target) { target = hit; held = 0; ax = dx; ay = dy; az = dz; }
        // En contenido web la cuenta solo avanza si la mirada esta quieta.
        if (target != null && target.content && dx * ax + dy * ay + dz * az < STILL_COS) {
            held = 0; ax = dx; ay = dy; az = dz;
        }
        if (target == null || locked || !target.clickable) return null;
        held += dt;
        if (held < dwell) return null;
        lock(dx, dy, dz);
        if (target.id.startsWith("k.") || target.id.startsWith("kb.")) lockedKey = target.id;
        return target;
    }

    /** Tambien se usa tras pulsar un boton fisico, para no activar dos veces. */
    public void lock(float dx, float dy, float dz) {
        locked = true; lockedKey = null; held = 0; lx = dx; ly = dy; lz = dz;
    }
}

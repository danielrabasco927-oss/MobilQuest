package com.mobilequest.core;

import java.util.List;

/** Navegacion con la cruceta: salta al boton mas cercano en la direccion pedida. */
public final class Focus {
    public static float yaw(Panel p) { return p.azimuth + (float) Math.atan2(p.u, p.distance); }
    public static float pitch(Panel p) { return (float) Math.atan2(p.y, Math.hypot(p.u, p.distance)); }

    /** Iman: el boton mas cercano a la direccion dada, si esta a menos de maxDegrees de su borde. */
    public static Panel nearest(List<Panel> panels, float yaw, float pitch, float maxDegrees) {
        Panel best = null;
        float bestGap = (float) Math.toRadians(maxDegrees);
        for (Panel p : panels) {
            if (!p.clickable || p.content) continue;
            float a = yaw(p) - yaw;
            a = (float) Math.abs(Math.atan2(Math.sin(a), Math.cos(a)));
            float b = Math.abs(pitch(p) - pitch);
            float ga = Math.max(0, a - p.width / 2 / p.distance), gb = Math.max(0, b - p.height / 2 / p.distance);
            float gap = (float) Math.hypot(ga, gb);
            if (gap < bestGap) { bestGap = gap; best = p; }
        }
        return best;
    }

    /** dx: -1 izquierda, 1 derecha; dy: -1 abajo, 1 arriba. */
    public static Panel next(List<Panel> panels, float fromYaw, float fromPitch, int dx, int dy) {
        Panel best = null;
        float bestCost = Float.MAX_VALUE;
        for (Panel p : panels) {
            if (!p.clickable) continue;
            float a = yaw(p) - fromYaw;
            a = (float) Math.atan2(Math.sin(a), Math.cos(a));
            float b = pitch(p) - fromPitch;
            float along = a * dx + b * dy, across = Math.abs(a * dy) + Math.abs(b * dx);
            if (along < .02f) continue;
            float cost = along + across * 2.5f;
            if (cost < bestCost) { bestCost = cost; best = p; }
        }
        return best;
    }
}

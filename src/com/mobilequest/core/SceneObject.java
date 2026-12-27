package com.mobilequest.core;

import java.util.ArrayList;
import java.util.List;

/** Objeto 3D colocado por el usuario (posicion alrededor de la cabeza). */
public final class SceneObject {
    public static final String[] NAMES = {"Robot", "Planta", "Cubo", "Lampara", "Trofeo"};
    public int type;
    public float azimuth, y = -.9f, distance = 2.2f, turn, scale = 1;

    public SceneObject(int type, float azimuth) { this.type = type; this.azimuth = azimuth; }

    public void resize(float f) { scale = Math.max(.4f, Math.min(2.5f, scale * f)); }

    /** Lo pone donde apunta el rayo, apoyado en esa direccion. */
    public void aim(float x, float dirY, float z) {
        azimuth = (float) Math.atan2(x, -z);
        double flat = Math.max(.2, Math.hypot(x, z));
        float ground = -1.2f;
        // Mirando hacia abajo se apoya en el suelo, mas cerca o mas lejos.
        if (dirY < -.2f) {
            distance = (float) Math.max(1.2, Math.min(4, ground * flat / dirY));
            y = ground;
        } else y = (float) Math.max(-1.2, Math.min(1.2, distance * dirY / flat));
    }

    public static String write(List<SceneObject> l) {
        StringBuilder s = new StringBuilder();
        for (SceneObject o : l)
            s.append(o.type).append(',').append(o.azimuth).append(',').append(o.y).append(',')
                    .append(o.distance).append(',').append(o.turn).append(',').append(o.scale).append(';');
        return s.toString();
    }

    public static List<SceneObject> read(String s) {
        List<SceneObject> l = new ArrayList<SceneObject>();
        for (String item : s.split(";")) {
            String[] f = item.split(",");
            if (f.length != 6) continue;
            try {
                SceneObject o = new SceneObject(Integer.parseInt(f[0]), Float.parseFloat(f[1]));
                if (o.type < 0 || o.type >= NAMES.length) continue;
                o.y = Float.parseFloat(f[2]); o.distance = Float.parseFloat(f[3]);
                o.turn = Float.parseFloat(f[4]); o.scale = Float.parseFloat(f[5]);
                l.add(o);
            } catch (NumberFormatException e) {
                // entrada corrupta: se ignora
            }
        }
        return l;
    }
}

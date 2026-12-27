package com.mobilequest.core;

/** Panel flotante sobre un cilindro alrededor del usuario, siempre mirando hacia el. */
public final class Panel {
    public final String id;
    public String title, subtitle = "", icon = "";
    public float azimuth, y, distance, width, height;
    public boolean clickable = true;
    /** Desplazamiento lateral dentro del plano (metros). */
    public float u;
    /** Icono de una app (android.graphics.Bitmap); core no depende de Android. */
    public Object image;
    /** Superficie de contenido (web/video): se pulsa en el punto mirado. */
    public boolean content;
    /** Ventana a la que pertenece, o null. */
    public VWindow window;
    /** Punto del ultimo impacto, 0..1 desde arriba a la izquierda. */
    public float hitX, hitY;

    public Panel(String id, String title, String icon, float azimuthDeg, float y,
                 float distance, float width, float height) {
        this.id = id; this.title = title; this.icon = icon;
        this.azimuth = (float) Math.toRadians(azimuthDeg);
        this.y = y; this.distance = distance; this.width = width; this.height = height;
    }

    /** Distancia a lo largo del rayo (desde el origen, unitario) o -1 si no lo toca. */
    public float hit(float dx, float dy, float dz) {
        float s = (float) Math.sin(azimuth), c = (float) Math.cos(azimuth);
        float denom = dx * s - dz * c;
        if (denom < 1e-4f) return -1;
        float t = distance / denom;
        float lu = dx * t * c + dz * t * s - u;
        float v = dy * t - y;
        if (Math.abs(lu) > width / 2 || Math.abs(v) > height / 2) return -1;
        hitX = lu / width + .5f;
        hitY = .5f - v / height;
        return t;
    }
}

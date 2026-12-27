package com.mobilequest.render;

import android.opengl.GLES20;
import java.nio.FloatBuffer;
import java.util.Random;

/** Habitacion futurista generada por codigo (sin modelos ni texturas). */
final class Room {
    private static final float FLOOR = -1.6f, TOP = 2.4f, H = 6f;
    // fondo, superficie, acento1, acento2
    private static final int[][] THEMES = {
        {0x050a18, 0x101c3a, 0x2aa8ff, 0x8a5cff}, {0x0d0618, 0x23123c, 0xb266ff, 0xff66d9},
        {0x03100a, 0x0b2a1c, 0x2bff99, 0x22d3ee}, {0x120612, 0x2a0f2e, 0xff2e88, 0x00f0ff},
        {0x8c929c, 0xc9ced6, 0x4a5568, 0x7b8494}, {0x000005, 0x080a1c, 0x6f8cff, 0xffffff}, {0x07060c, 0x17131f, 0x39ff14, 0xff1f4b},
        {0x0b1420, 0x1b2a3d, 0x4f9dff, 0xc7b8ff}};

    static int accent(int theme) { return 0xFF000000 | THEMES[theme][2]; }
    static int background(int theme) { return THEMES[theme][0]; }

    private final float[] tri = new float[120000], line = new float[20000], pts = new float[8000];
    private final float[] holo = new float[14000];
    private int nt, nl, np, nh;
    private FloatBuffer tb, lb, pb, hb;

    void build(int theme, int quality, int env) {
        nt = nl = np = nh = 0;
        int[] t = THEMES[theme];
        boolean space = env == 3 || env == 5;
        // Suelo y rejilla.
        quad(t[1], -H, FLOOR, -H, H, FLOOR, -H, H, FLOOR, H, -H, FLOOR, H);
        for (float i = -H; i <= H; i += 1f) {
            seg(t[2], 0.45f, i, FLOOR + .002f, -H, i, FLOOR + .002f, H);
            seg(t[2], 0.45f, -H, FLOOR + .002f, i, H, FLOOR + .002f, i);
        }
        // Plataforma.
        ring(t[3], FLOOR + .01f, 1.0f);
        ring(t[2], FLOOR + .01f, 1.15f);
        if (!space) {
            for (int side = 0; side < 4; side++) wall(side, t);
            quad(t[0], -H, TOP, -H, H, TOP, -H, H, TOP, H, -H, TOP, H);
            for (float r = 1.6f; r < 4f; r += 1.1f) ring(r > 2 ? t[2] : t[3], TOP - .01f, r);
        }
        Random rnd = new Random(7);
        int stars = (space ? 500 : 60) * (quality + 1) / 2;
        for (int i = 0; i < stars && np < pts.length - 7; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            float r = 3.5f + rnd.nextFloat() * 2f;
            float y = space ? rnd.nextFloat() * 8 - 1.5f : rnd.nextFloat() * 3.6f - 1.4f;
            np = vertex(pts, np, (float) Math.cos(a) * r, y, (float) Math.sin(a) * r, t[3], 1);
        }
        decorate(env, t);
        globe(t, quality);
        tb = Gl.buffer(tri); lb = Gl.buffer(line); pb = Gl.buffer(pts); hb = Gl.buffer(holo);
    }

    private void decorate(int env, int[] t) {
        int dark = mix(t[1], 0x000000, .3f);
        if (env == 0 || env == 1 || env == 6) {
            // Sofa, estanterias y macetas.
            box(dark, -4.6f, FLOOR, -1.4f, -3.6f, FLOOR + .55f, 1.4f);
            box(t[1], -4.9f, FLOOR, -1.4f, -4.55f, FLOOR + 1.2f, 1.4f);
            for (int i = 0; i < 3; i++) {
                float y = -.5f + i * .55f;
                box(dark, 4.6f, y, -1.8f, 5.0f, y + .06f, 1.8f);
                for (int k = 0; k < 7; k++)
                    box(mix(t[2], t[3], (k + i) % 4 / 3f), 4.7f, y + .06f, -1.6f + k * .48f, 4.9f, y + .2f + (k * 7 + i) % 3 * .07f, -1.45f + k * .48f);
            }
            for (int sx = -1; sx <= 1; sx += 2) plant(sx * 3.6f, -3.6f);
        }
        if (env == 1) { // Gamer: escritorio con monitores y torre
            box(dark, -1.6f, FLOOR + .7f, -5.0f, 1.6f, FLOOR + .8f, -4.2f);
            for (int i = -1; i <= 1; i++) {
                box(0x0a0a10, i * 1.0f - .45f, FLOOR + .95f, -4.8f, i * 1.0f + .45f, FLOOR + 1.5f, -4.75f);
                box(i == 0 ? t[3] : t[2], i * 1.0f - .4f, FLOOR + 1.0f, -4.75f, i * 1.0f + .4f, FLOOR + 1.45f, -4.73f);
            }
            box(dark, 1.9f, FLOOR, -4.8f, 2.3f, FLOOR + .9f, -4.3f);
            box(t[2], 1.95f, FLOOR + .1f, -4.3f, 2.0f, FLOOR + .8f, -4.28f);
        }
        if (env == 4) { // Cine: pantalla y butacas
            box(0x101014, -4.4f, -.9f, -5.7f, 4.4f, 2.2f, -5.65f);
            for (int row = 0; row < 2; row++)
                for (int i = -4; i <= 4; i++) {
                    float x = i * .8f, z = 2.2f + row * 1.3f;
                    box(0x5a1020, x - .3f, FLOOR, z, x + .3f, FLOOR + .45f, z + .5f);
                    box(0x6e1428, x - .3f, FLOOR, z + .5f, x + .3f, FLOOR + 1.0f, z + .65f);
                }
        }
        if (env == 5) { // Naturaleza: arboles y montanas
            Random r = new Random(3);
            for (int i = 0; i < 26; i++) {
                double a = i * Math.PI * 2 / 26;
                float d = 4.4f + r.nextFloat(), x = (float) Math.cos(a) * d, z = (float) Math.sin(a) * d;
                box(0x3b2a1a, x - .08f, FLOOR, z - .08f, x + .08f, FLOOR + .6f, z + .08f);
                cone(0x1f6b3a, x, FLOOR + .5f, z, .55f, 1.0f + r.nextFloat());
                cone(0x26304a, x * 1.5f, FLOOR, z * 1.5f, 2.2f, 1.6f + r.nextFloat() * 2);
            }
        }
        if (env == 6) // Laboratorio: servidores con luces
            for (int i = -3; i <= 3; i++) {
                box(0x0c1016, i * .9f - .35f, FLOOR, 4.6f, i * .9f + .35f, 1.0f, 5.1f);
                for (int k = 0; k < 8; k++)
                    box((i + k) % 3 == 0 ? t[3] : t[2], i * .9f - .25f, -1.3f + k * .27f, 4.58f, i * .9f + .1f * (k % 3), -1.26f + k * .27f, 4.6f);
            }
    }

    private void plant(float x, float z) {
        box(0x7a4a32, x - .18f, FLOOR, z - .18f, x + .18f, FLOOR + .35f, z + .18f);
        for (int i = 0; i < 3; i++) cone(mix(0x1f7a44, 0x000000, i * .12f), x, FLOOR + .3f + i * .22f, z, .34f - i * .07f, .5f);
    }

    private void box(int c, float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(c, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
        quad(mix(c, 0, .2f), x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(mix(c, 0, .2f), x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        quad(mix(c, 0, .4f), x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(mix(c, 0, .4f), x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
    }

    private void cone(int c, float x, float y, float z, float r, float h) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, b = (i + 1) * Math.PI / 4;
            float ax = x + (float) Math.cos(a) * r, az = z + (float) Math.sin(a) * r;
            float bx = x + (float) Math.cos(b) * r, bz = z + (float) Math.sin(b) * r;
            quad(mix(c, 0, i % 4 * .1f), ax, y, az, bx, y, bz, x, y + h, z, x, y + h, z);
        }
    }

    /** Globo holografico, centrado en el origen (se coloca y gira al dibujar). */
    private void globe(int[] t, int quality) {
        int n = quality == 0 ? 16 : 32;
        for (int k = 1; k < 8; k++) {
            double lat = -Math.PI / 2 + k * Math.PI / 8, lon = k * Math.PI / 7;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
                nh = point(nh, a, lat, t[2]); nh = point(nh, b, lat, t[2]);
                nh = point(nh, lon, a, t[3]); nh = point(nh, lon, b, t[3]);
            }
        }
    }

    private int point(int n, double lon, double lat, int c) {
        float r = .35f;
        return vertex(holo, n, r * (float) (Math.cos(lat) * Math.cos(lon)), r * (float) Math.sin(lat),
                r * (float) (Math.cos(lat) * Math.sin(lon)), c, 1);
    }

    void drawHologram(int aPos, int aColor) { batch(aPos, aColor, hb, GLES20.GL_LINES, nh / 7); }

    void drawParticles(int aPos, int aColor) { batch(aPos, aColor, pb, GLES20.GL_POINTS, np / 7); }

    /** Pared en coordenadas locales (u a lo ancho), girada 90 grados * side. */
    private void wall(int side, int[] t) {
        wallQuad(side, t[0], -H, FLOOR, H, TOP, H);
        // Ventanal panoramico con horizonte y ciudad.
        float d = H - .02f;
        wallQuad(side, mix(t[0], 0x000000, .5f), -3.6f, -.5f, 3.6f, 1.7f, d);
        wallQuad(side, mix(t[0], t[3], .35f), -3.6f, -.5f, 3.6f, .0f, d - .01f);
        Random r = new Random(side + 1);
        for (float u = -3.5f; u < 3.3f; u += .42f) {
            float top = -.2f + r.nextFloat() * 1.1f;
            wallQuad(side, mix(t[0], t[2], .12f), u, -.5f, u + .34f, top, d - .02f);
            wallQuad(side, t[2], u + .08f, top - .12f, u + .12f, top - .08f, d - .03f);
        }
        // Marco, montantes, tiras de luz y columnas.
        for (float u = -3.6f; u <= 3.61f; u += 2.4f) wallQuad(side, t[1], u - .06f, -.55f, u + .06f, 1.75f, d - .04f);
        wallQuad(side, t[2], -3.7f, 1.72f, 3.7f, 1.78f, d - .05f);
        wallQuad(side, t[2], -3.7f, -.58f, 3.7f, -.52f, d - .05f);
        wallQuad(side, t[3], -H, FLOOR + .05f, H, FLOOR + .11f, d);
        wallQuad(side, t[3], -4.8f, FLOOR, -4.68f, TOP, d);
        wallQuad(side, t[3], 4.68f, FLOOR, 4.8f, TOP, d);
    }

    private void wallQuad(int side, int c, float u0, float y0, float u1, float y1, float d) {
        float[] a = rot(side, u0, d), b = rot(side, u1, d);
        quad(c, a[0], y0, a[1], b[0], y0, b[1], b[0], y1, b[1], a[0], y1, a[1]);
    }

    private static float[] rot(int side, float u, float d) {
        switch (side) {
            case 0: return new float[]{u, -d};
            case 1: return new float[]{d, u};
            case 2: return new float[]{-u, d};
            default: return new float[]{-d, -u};
        }
    }

    private static int mix(int a, int b, float f) {
        int r = 0;
        for (int s = 0; s <= 16; s += 8)
            r |= (int) (((a >> s) & 255) * (1 - f) + ((b >> s) & 255) * f) << s;
        return r;
    }

    private void quad(int c, float... v) {
        int[] idx = {0, 1, 2, 0, 2, 3};
        for (int i : idx) {
            // Luz ambiental simple: mas oscuro cerca del suelo.
            float light = .75f + .25f * Math.min(1, (v[i * 3 + 1] - FLOOR) / 2.5f);
            nt = vertex(tri, nt, v[i * 3], v[i * 3 + 1], v[i * 3 + 2], c, light);
        }
    }

    private void seg(int c, float light, float... v) {
        nl = vertex(line, nl, v[0], v[1], v[2], c, light);
        nl = vertex(line, nl, v[3], v[4], v[5], c, light);
    }

    private void ring(int c, float y, float r) {
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, b = (i + 1) * Math.PI / 24;
            seg(c, 1, (float) Math.cos(a) * r, y, (float) Math.sin(a) * r, (float) Math.cos(b) * r, y, (float) Math.sin(b) * r);
        }
    }

    private static int vertex(float[] a, int n, float x, float y, float z, int c, float light) {
        a[n++] = x; a[n++] = y; a[n++] = z;
        a[n++] = ((c >> 16) & 255) / 255f * light;
        a[n++] = ((c >> 8) & 255) / 255f * light;
        a[n++] = (c & 255) / 255f * light;
        a[n++] = 1;
        return n;
    }

    void draw(int aPos, int aColor) {
        batch(aPos, aColor, tb, GLES20.GL_TRIANGLES, nt / 7);
        batch(aPos, aColor, lb, GLES20.GL_LINES, nl / 7);
    }

    private static void batch(int aPos, int aColor, FloatBuffer b, int mode, int count) {
        b.position(0);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 28, b);
        b.position(3);
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, 28, b);
        GLES20.glDrawArrays(mode, 0, count);
    }
}

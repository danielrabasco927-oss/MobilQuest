package com.mobilequest.render;

import android.opengl.GLES20;
import java.nio.FloatBuffer;

/** Modelos 3D sencillos generados por codigo, con sombreado por cara. Origen en la base. */
final class Models {
    private final float[] v = new float[20000];
    private int n;
    private final FloatBuffer[] buffers = new FloatBuffer[6];
    private final int[] counts = new int[6];

    Models() {
        // Robot
        box(0xdfe6f5, -.14f, .18f, -.10f, .14f, .48f, .10f);
        box(0xdfe6f5, -.17f, .52f, -.13f, .17f, .76f, .13f);
        box(0x0b1530, -.13f, .56f, .13f, .13f, .72f, .14f);
        box(0x2ad4ff, -.09f, .62f, .14f, -.04f, .67f, .15f);
        box(0x2ad4ff, .04f, .62f, .14f, .09f, .67f, .15f);
        box(0x2aa8ff, -.01f, .76f, -.01f, .01f, .84f, .01f);
        box(0x8a5cff, -.035f, .84f, -.035f, .035f, .90f, .035f);
        box(0x9aa6c4, -.23f, .22f, -.05f, -.16f, .46f, .05f);
        box(0x9aa6c4, .16f, .22f, -.05f, .23f, .46f, .05f);
        box(0x9aa6c4, -.11f, 0, -.06f, -.03f, .18f, .08f);
        box(0x9aa6c4, .03f, 0, -.06f, .11f, .18f, .08f);
        box(0x2aa8ff, -.07f, .30f, .10f, .07f, .40f, .11f);
        store(0);
        // Planta
        box(0x8a5236, -.12f, 0, -.12f, .12f, .22f, .12f);
        for (int i = 0; i < 4; i++) pyramid(0x2f9e55, 0, .18f + i * .13f, 0, .24f - i * .04f, .24f);
        store(1);
        // Cubo
        box(0x8a5cff, -.2f, .05f, -.2f, .2f, .45f, .2f);
        box(0x2ad4ff, -.08f, .17f, -.21f, .08f, .33f, .21f);
        store(2);
        // Lampara
        box(0x333a4d, -.14f, 0, -.14f, .14f, .04f, .14f);
        box(0x777f96, -.015f, .04f, -.015f, .015f, .7f, .015f);
        pyramid(0xffd27a, 0, .62f, 0, .2f, .22f);
        store(3);
        // Trofeo
        box(0x5a3a22, -.14f, 0, -.14f, .14f, .1f, .14f);
        box(0xe0a82e, -.03f, .1f, -.03f, .03f, .28f, .03f);
        box(0xffc94a, -.13f, .28f, -.13f, .13f, .5f, .13f);
        box(0xffc94a, -.2f, .36f, -.02f, -.13f, .46f, .02f);
        box(0xffc94a, .13f, .36f, -.02f, .2f, .46f, .02f);
        store(4);
        // Jugador (otra persona o bot rival)
        box(0xff8a3d, -.18f, .35f, -.11f, .18f, .85f, .11f);
        box(0xffd2a6, -.14f, .9f, -.12f, .14f, 1.18f, .12f);
        box(0x222a40, -.10f, 1.02f, .12f, .10f, 1.10f, .13f);
        box(0xd96a22, -.28f, .38f, -.06f, -.20f, .82f, .06f);
        box(0xd96a22, .20f, .38f, -.06f, .28f, .82f, .06f);
        box(0x33406b, -.15f, 0, -.08f, -.03f, .35f, .08f);
        box(0x33406b, .03f, 0, -.08f, .15f, .35f, .08f);
        store(5);
    }

    private void store(int i) {
        float[] copy = new float[n];
        System.arraycopy(v, 0, copy, 0, n);
        buffers[i] = Gl.buffer(copy);
        counts[i] = n / 7;
        n = 0;
    }

    void draw(int type, int aPos, int aColor) {
        FloatBuffer b = buffers[type];
        b.position(0);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 28, b);
        b.position(3);
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, 28, b);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, counts[type]);
    }

    private void tri(int c, float light, float... p) {
        for (int i = 0; i < 9; i += 3) {
            v[n++] = p[i]; v[n++] = p[i + 1]; v[n++] = p[i + 2];
            v[n++] = ((c >> 16) & 255) / 255f * light;
            v[n++] = ((c >> 8) & 255) / 255f * light;
            v[n++] = (c & 255) / 255f * light;
            v[n++] = 1;
        }
    }

    private void quad(int c, float light, float... p) {
        tri(c, light, p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8]);
        tri(c, light, p[0], p[1], p[2], p[6], p[7], p[8], p[9], p[10], p[11]);
    }

    private void box(int c, float x0, float y0, float z0, float x1, float y1, float z1) {
        quad(c, 1f, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
        quad(c, .45f, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(c, .85f, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(c, .6f, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        quad(c, .7f, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(c, .7f, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
    }

    private void pyramid(int c, float x, float y, float z, float r, float h) {
        float[][] p = {{x - r, z - r}, {x + r, z - r}, {x + r, z + r}, {x - r, z + r}};
        float[] light = {.6f, .75f, .95f, .7f};
        for (int i = 0; i < 4; i++) {
            float[] a = p[i], b = p[(i + 1) % 4];
            tri(c, light[i], a[0], y, a[1], b[0], y, b[1], x, y + h, z);
        }
    }
}

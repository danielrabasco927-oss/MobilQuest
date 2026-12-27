package com.mobilequest.render;

import android.opengl.GLES20;
import android.opengl.Matrix;
import com.mobilequest.core.BlockWorld;
import com.mobilequest.core.TagGame;
import com.mobilequest.core.Session;
import java.nio.FloatBuffer;

/** Dibuja los juegos 3D (bloques y arena). */
final class World {
    private static final float B = .5f; // metros por bloque
    private float[] v = new float[1 << 16];
    private int n;
    private FloatBuffer blocks, arena;
    private int blockCount, arenaCount, built = -1;
    private final float[] m = new float[16], o = new float[16];

    private void vertex(float x, float y, float z, int c, float light) {
        if (n + 7 > v.length) v = java.util.Arrays.copyOf(v, v.length * 2);
        v[n++] = x; v[n++] = y; v[n++] = z;
        v[n++] = ((c >> 16) & 255) / 255f * light;
        v[n++] = ((c >> 8) & 255) / 255f * light;
        v[n++] = (c & 255) / 255f * light;
        v[n++] = 1;
    }

    private void quad(int c, float light, float... p) {
        int[] idx = {0, 1, 2, 0, 2, 3};
        for (int i : idx) vertex(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], c, light);
    }

    private void buildBlocks(BlockWorld w) {
        n = 0;
        for (int y = 0; y < BlockWorld.HEIGHT; y++)
            for (int k = 0; k < BlockWorld.SIZE; k++)
                for (int i = 0; i < BlockWorld.SIZE; i++) {
                    int t = w.get(i, y, k);
                    if (t == 0) continue;
                    int c = BlockWorld.COLORS[t - 1];
                    float shade = ((i + k + y) & 1) == 0 ? 1 : .9f; // damero para ver cada bloque
                    float x0 = i * B, x1 = x0 + B, y0 = y * B, y1 = y0 + B, z0 = k * B, z1 = z0 + B;
                    if (w.get(i, y + 1, k) == 0) quad(c, shade, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
                    if (w.get(i, y, k + 1) == 0) quad(c, .75f * shade, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
                    if (w.get(i, y, k - 1) == 0) quad(c, .75f * shade, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
                    if (w.get(i + 1, y, k) == 0) quad(c, .6f * shade, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
                    if (w.get(i - 1, y, k) == 0) quad(c, .6f * shade, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
                    if (y > 0 && w.get(i, y - 1, k) == 0) quad(c, .45f, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
                }
        blocks = Gl.buffer(java.util.Arrays.copyOf(v, Math.max(7, n)));
        blockCount = n / 7;
        built = w.version;
    }

    private void buildArena() {
        n = 0;
        float s = TagGame.RADIUS;
        for (int i = -9; i < 9; i++)
            for (int k = -9; k < 9; k++)
                if (i * i + k * k < s * s)
                    quad((i + k & 1) == 0 ? 0x233a6b : 0x1a2a50, 1, i, 0, k, i + 1, 0, k, i + 1, 0, k + 1, i, 0, k + 1);
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16;
            float ax = (float) Math.cos(a) * s, az = (float) Math.sin(a) * s;
            float bx = (float) Math.cos(b) * s, bz = (float) Math.sin(b) * s;
            quad(i % 2 == 0 ? 0x8a5cff : 0x2aa8ff, .9f, ax, 0, az, bx, 0, bz, bx, .7f, bz, ax, .7f, az);
        }
        arena = Gl.buffer(java.util.Arrays.copyOf(v, n));
        arenaCount = n / 7;
    }

    private static void draw(FloatBuffer b, int count) {
        b.position(0);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 28, b);
        b.position(3);
        GLES20.glVertexAttribPointer(1, 4, GLES20.GL_FLOAT, false, 28, b);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
    }

    /** Ojos a 1,6 m sobre el suelo. El programa de color debe estar activo. */
    void blocks(BlockWorld w, float[] mvp, int uMvp) {
        if (built != w.version || blocks == null) buildBlocks(w);
        Matrix.translateM(m, 0, mvp, 0, -w.x * B, -(w.feet() * B + 1.6f), -w.z * B);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, m, 0);
        draw(blocks, blockCount);
    }

    void arena(TagGame g, Models models, float time, float[] mvp, int uMvp) {
        if (arena == null) buildArena();
        Matrix.translateM(m, 0, mvp, 0, -g.x, -1.6f, -g.z);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, m, 0);
        draw(arena, arenaCount);
        for (int i = 0; i < TagGame.BOTS; i++) {
            Matrix.translateM(o, 0, m, 0, g.bx[i], Math.abs((float) Math.sin(time * 6 + i)) * .12f, g.bz[i]);
            Matrix.rotateM(o, 0, (float) Math.toDegrees(Math.atan2(g.x - g.bx[i], g.z - g.bz[i])), 0, 1, 0);
            Matrix.scaleM(o, 0, 1.4f, 1.4f, 1.4f);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, o, 0);
            models.draw(0, 0, 1);
        }
    }

    /** Otras personas y bots companeros. */
    void people(String game, Session s, BlockWorld w, TagGame g, Models models, float[] mvp, int uMvp) {
        boolean tag = "tag".equals(game);
        if (tag) Matrix.translateM(m, 0, mvp, 0, -g.x, -1.6f, -g.z);
        else Matrix.translateM(m, 0, mvp, 0, -w.x * B, -(w.feet() * B + 1.6f), -w.z * B);
        for (Session.Player p : s.players.values())
            if (p.game.equals(game))
                person(models, uMvp, tag ? p.x : p.x * B, tag ? 0 : p.feet * B, tag ? p.z : p.z * B);
        if (tag) for (TagGame.Rival r : g.rivals) person(models, uMvp, r.x, 0, r.z);
        else if (!s.online()) person(models, uMvp, w.botX * B, B, w.botZ * B);
    }

    private void person(Models models, int uMvp, float x, float y, float z) {
        Matrix.translateM(o, 0, m, 0, x, y, z);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, o, 0);
        models.draw(5, 0, 1);
    }

    /** Los buferes son de CPU; basta marcar para reconstruir. */
    void invalidate() { built = -1; arena = null; }
}

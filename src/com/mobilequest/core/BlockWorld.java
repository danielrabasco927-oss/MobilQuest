package com.mobilequest.core;

import java.util.Random;

/** "Bloques": mundo de cubos para construir. Coordenadas en bloques (1 bloque = 0,5 m). */
public final class BlockWorld {
    public static final int SIZE = 20, HEIGHT = 8;
    public static final String[] NAMES = {"Hierba", "Tierra", "Piedra", "Madera", "Hojas", "Cristal", "Ladrillo", "Oro"};
    public static final int[] COLORS = {0x4caf50, 0x8d6e48, 0x8a8f98, 0xa9743f, 0x2e7d46, 0x9fe4ff, 0xc0533c, 0xffc94a};

    private final byte[] cells = new byte[SIZE * SIZE * HEIGHT]; // 0 = aire, n = tipo n-1
    public int version;
    public float x = SIZE / 2 + .5f, z = SIZE / 2 + .5f;
    public int brush = 3;
    public boolean removing;

    public BlockWorld() { generate(); }

    public void generate() {
        java.util.Arrays.fill(cells, (byte) 0);
        built = 0;
        for (int i = 0; i < SIZE; i++)
            for (int k = 0; k < SIZE; k++) set(i, 0, k, 1);
        Random r = new Random(5);
        for (int t = 0; t < 7; t++) {
            int tx = r.nextInt(SIZE - 4) + 2, tz = r.nextInt(SIZE - 4) + 2;
            if (Math.abs(tx - SIZE / 2) < 3 && Math.abs(tz - SIZE / 2) < 3) continue;
            for (int y = 1; y <= 3; y++) set(tx, y, tz, 4);
            for (int i = -1; i <= 1; i++)
                for (int k = -1; k <= 1; k++) set(tx + i, 4, tz + k, 5);
            set(tx, 5, tz, 5);
        }
        x = z = SIZE / 2 + .5f;
    }

    public static boolean inside(int i, int y, int k) {
        return i >= 0 && i < SIZE && k >= 0 && k < SIZE && y >= 0 && y < HEIGHT;
    }

    public int get(int i, int y, int k) { return inside(i, y, k) ? cells[(y * SIZE + k) * SIZE + i] : 0; }

    public void set(int i, int y, int k, int v) {
        if (!inside(i, y, k)) return;
        cells[(y * SIZE + k) * SIZE + i] = (byte) v;
        version++;
    }

    /** Altura del suelo pisable bajo el jugador, empezando a buscar desde "from". */
    private int floor(int i, int k, int from) {
        for (int y = Math.min(HEIGHT - 1, from); y >= 0; y--) if (get(i, y, k) != 0) return y + 1;
        return 0;
    }

    private int feet = 1;
    public int feet() { return feet; }

    /** Anda; sube escalones de un bloque y no atraviesa paredes. */
    public void move(float dx, float dz) {
        float nx = Math.max(.3f, Math.min(SIZE - .3f, x + dx)), nz = Math.max(.3f, Math.min(SIZE - .3f, z + dz));
        int f = floor((int) nx, (int) nz, feet);
        if (get((int) nx, feet + 1, (int) nz) != 0) return; // pared
        x = nx;
        z = nz;
        feet = Math.max(1, f);
    }

    /**
     * Rayo desde los ojos (en bloques). Devuelve {i,y,k, i,y,k anterior} del primer
     * bloque tocado, o null. El "anterior" es el hueco donde se colocaria uno nuevo.
     */
    public int[] ray(float ox, float oy, float oz, float dx, float dy, float dz) {
        int pi = (int) Math.floor(ox), py = (int) Math.floor(oy), pk = (int) Math.floor(oz);
        for (float t = 0; t < 10; t += .04f) {
            int i = (int) Math.floor(ox + dx * t), y = (int) Math.floor(oy + dy * t), k = (int) Math.floor(oz + dz * t);
            if (get(i, y, k) != 0) return new int[]{i, y, k, pi, py, pk};
            pi = i; py = y; pk = k;
        }
        return null;
    }

    /** Pone o quita segun el modo. La capa del suelo no se puede quitar. */
    /** Ultimo cambio {i,y,k,valor}, para enviarlo a la sala. */
    public int[] last;

    /** Bot constructor: levanta un muro y una torre poco a poco, solo en huecos libres. */
    private int built;
    private static final int[][] PLAN = plan();
    public float botX = 6.5f, botZ = 6.5f;

    private static int[][] plan() {
        java.util.List<int[]> l = new java.util.ArrayList<int[]>();
        for (int y = 1; y <= 3; y++)
            for (int i = 4; i <= 8; i++)
                if (y < 3 || i % 2 == 0) l.add(new int[]{i, y, 5, 7});
        for (int y = 1; y <= 5; y++) l.add(new int[]{15, y, 14, y == 5 ? 8 : 3});
        return l.toArray(new int[0][]);
    }

    public boolean botBuild() {
        while (built < PLAN.length) {
            int[] c = PLAN[built++];
            if (get(c[0], c[1], c[2]) != 0 || (c[0] == (int) x && c[2] == (int) z)) continue;
            set(c[0], c[1], c[2], c[3]);
            botX = c[0] + .5f;
            botZ = c[2] + 1.8f;
            return true;
        }
        return false;
    }

    public boolean use(float ox, float oy, float oz, float dx, float dy, float dz) {
        int[] h = ray(ox, oy, oz, dx, dy, dz);
        if (h == null) return false;
        if (removing) {
            if (h[1] == 0) return false;
            set(h[0], h[1], h[2], 0);
            last = new int[]{h[0], h[1], h[2], 0};
        } else {
            boolean onMe = h[3] == (int) x && h[5] == (int) z && h[4] >= feet && h[4] <= feet + 2;
            if (!inside(h[3], h[4], h[5]) || onMe) return false;
            set(h[3], h[4], h[5], brush + 1);
            last = new int[]{h[3], h[4], h[5], brush + 1};
        }
        return true;
    }

    public String write() {
        StringBuilder s = new StringBuilder(cells.length);
        for (byte c : cells) s.append((char) ('0' + c));
        return s.toString();
    }

    public void read(String s) {
        if (s == null || s.length() != cells.length) return;
        for (int i = 0; i < cells.length; i++) {
            int v = s.charAt(i) - '0';
            cells[i] = (byte) (v >= 0 && v <= NAMES.length ? v : 0);
        }
        version++;
    }
}

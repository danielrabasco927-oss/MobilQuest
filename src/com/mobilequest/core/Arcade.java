package com.mobilequest.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Juegos de paneles: Parejas, Tres en raya, Secuencia y Meteoritos. */
public final class Arcade {
    private final Random r;
    public Arcade(long seed) { r = new Random(seed); newMemory(); newTicTac(); }

    public String current = "";
    private float wait;

    public void start(String game) {
        current = game;
        wait = 0;
        if (game.equals("memory")) newMemory();
        else if (game.equals("tictac")) newTicTac();
        else if (game.equals("simon")) { sequence.clear(); lit = -1; over = false; grow(); }
        else if (game.equals("meteor")) newMeteors();
    }

    // --- Parejas ---
    private static final String[] SYMBOLS = {"\u2605", "\u2665", "\u266b", "\u2600", "\u263e", "\u2708"};
    final int[] cards = new int[12];
    final boolean[] found = new boolean[12];
    int first = -1, second = -1, tries;

    private void newMemory() {
        for (int i = 0; i < 12; i++) { cards[i] = i / 2; found[i] = false; }
        for (int i = 11; i > 0; i--) {
            int j = r.nextInt(i + 1), t = cards[i];
            cards[i] = cards[j];
            cards[j] = t;
        }
        first = second = -1;
        tries = 0;
    }

    private void flip(int i) {
        if (found[i] || i == first || second >= 0) return;
        if (first < 0) { first = i; return; }
        second = i;
        tries++;
        if (cards[first] == cards[second]) {
            found[first] = found[second] = true;
            first = second = -1;
        } else wait = 1.2f;
    }

    // --- Tres en raya (tu: X; la maquina: O) ---
    final int[] board = new int[9];
    private static final int[][] LINES = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};

    private void newTicTac() { java.util.Arrays.fill(board, 0); }

    int winner() {
        for (int[] l : LINES)
            if (board[l[0]] != 0 && board[l[0]] == board[l[1]] && board[l[1]] == board[l[2]]) return board[l[0]];
        for (int c : board) if (c == 0) return 0;
        return 3; // empate
    }

    private int completing(int who) {
        for (int[] l : LINES) {
            int mine = 0, empty = -1;
            for (int i : l) if (board[i] == who) mine++; else if (board[i] == 0) empty = i;
            if (mine == 2 && empty >= 0) return empty;
        }
        return -1;
    }

    private void mark(int i) {
        if (board[i] != 0 || winner() != 0) return;
        board[i] = 1;
        if (winner() != 0) return;
        int m = completing(2);
        if (m < 0) m = completing(1);
        if (m < 0 && board[4] == 0 && r.nextInt(4) > 0) m = 4;
        while (m < 0) { int c = r.nextInt(9); if (board[c] == 0) m = c; }
        board[m] = 2;
    }

    // --- Secuencia ---
    private static final String[] PADS = {"ROJO", "VERDE", "AZUL", "AMARILLO"};
    final List<Integer> sequence = new ArrayList<Integer>();
    int lit = -1, pressed, showing;
    boolean over;
    private float showTime;

    private void grow() {
        sequence.add(r.nextInt(4));
        pressed = 0;
        showing = 0;
        showTime = -.8f;
    }

    boolean listening() { return !over && showing >= sequence.size(); }

    private void press(int i) {
        if (!listening()) return;
        if (sequence.get(pressed) != i) { over = true; return; }
        if (++pressed == sequence.size()) grow();
    }

    // --- Meteoritos ---
    final float[] az = new float[4], my = new float[4], dist = new float[4];
    final int[] id = new int[4];
    int score, lives, serial;

    private void newMeteors() {
        score = 0;
        lives = 3;
        for (int i = 0; i < 4; i++) spawn(i, 5 + i);
    }

    private void spawn(int i, float d) {
        az[i] = r.nextFloat() * 110 - 55;
        my[i] = r.nextFloat() * 1.6f - .6f;
        dist[i] = d;
        id[i] = ++serial;
    }

    /** true si hay que redibujar. */
    public boolean update(float dt) {
        if (current.equals("memory") && second >= 0 && (wait -= dt) <= 0) { first = second = -1; return true; }
        if (current.equals("simon") && !over && showing < sequence.size()) {
            showTime += dt;
            int before = lit;
            lit = showTime >= 0 && showTime < .55f ? sequence.get(showing) : -1;
            if (showTime >= .8f) { showTime = 0; showing++; lit = -1; return true; }
            return lit != before;
        }
        if (current.equals("meteor") && lives > 0) {
            for (int i = 0; i < 4; i++) {
                dist[i] -= dt * (.35f + Math.min(.6f, score * .02f));
                if (dist[i] < 1.3f) { lives--; spawn(i, 6); }
            }
            return true;
        }
        return false;
    }

    public void activate(String cmd) {
        if (cmd.equals("new")) { start(current); return; }
        int i = Integer.parseInt(cmd.substring(1));
        if (cmd.charAt(0) == 'c') flip(i);
        else if (cmd.charAt(0) == 't') mark(i);
        else if (cmd.charAt(0) == 's') press(i);
        else if (cmd.charAt(0) == 'm')
            for (int k = 0; k < 4; k++)
                if (id[k] == i && lives > 0) { score++; spawn(k, 6); }
    }

    public List<Panel> panels() {
        List<Panel> l = new ArrayList<Panel>();
        String head = "", sub = "";
        if (current.equals("memory")) {
            int done = 0;
            for (boolean f : found) if (f) done++;
            head = done == 12 ? "Completado" : "Parejas";
            sub = "Intentos: " + tries;
            for (int i = 0; i < 12; i++) {
                boolean up = found[i] || i == first || i == second;
                add(l, "c" + i, up ? SYMBOLS[cards[i]] : "?", (i % 4 - 1.5f) * 13, .38f - (i / 4) * .44f, 2.3f, .46f, .4f);
            }
        } else if (current.equals("tictac")) {
            int w = winner();
            head = w == 1 ? "Has ganado" : w == 2 ? "Gana la maquina" : w == 3 ? "Empate" : "Tres en raya";
            sub = "Tu juegas con X";
            for (int i = 0; i < 9; i++)
                add(l, "t" + i, board[i] == 1 ? "X" : board[i] == 2 ? "O" : "", (i % 3 - 1) * 14, .4f - (i / 3) * .46f, 2.3f, .5f, .42f);
        } else if (current.equals("simon")) {
            head = over ? "Fallaste" : listening() ? "Tu turno" : "Mira la secuencia";
            sub = "Ronda " + sequence.size();
            for (int i = 0; i < 4; i++)
                add(l, "s" + i, (lit == i ? "\u25cf " : "") + PADS[i] + (lit == i ? " \u25cf" : ""),
                        (i % 2 == 0 ? -10 : 10), i < 2 ? .25f : -.4f, 2.2f, .7f, .55f);
        } else if (current.equals("meteor")) {
            head = lives > 0 ? "Meteoritos: " + score : "Fin: " + score + " puntos";
            sub = "Vidas: " + Math.max(0, lives);
            for (int i = 0; i < 4 && lives > 0; i++)
                add(l, "m" + id[i], "\u2739", az[i], my[i], dist[i], .5f, .5f);
        }
        Panel title = new Panel("title", head, "", 0, .98f, 2.3f, 1.3f, .32f);
        title.subtitle = sub;
        title.clickable = false;
        l.add(title);
        add(l, "new", "Otra vez", -9, -1.02f, 2.3f, .6f, .28f);
        return l;
    }

    private static void add(List<Panel> l, String id, String t, float az, float y, float d, float w, float h) {
        l.add(new Panel("a." + id, t, "", az, y, d, w, h));
    }
}

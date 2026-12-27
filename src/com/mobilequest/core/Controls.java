package com.mobilequest.core;

/** Botones del mando configurables. Los codigos son los de android.view.KeyEvent. */
public final class Controls {
    public static final int SELECT = 0, BACK = 1, RECENTER = 2, MENU = 3, PLAY = 4, UP = 5, DOWN = 6;
    public static final String[] NAMES = {"Seleccionar", "Atras", "Recentrar", "Menu", "Play / Pausa",
            "Subir pagina", "Bajar pagina"};
    // A, B, Y, X, START, L1, R1
    private static final int[] DEFAULTS = {96, 97, 100, 99, 108, 102, 103};

    private final int[] keys = DEFAULTS.clone();

    public int key(int action) { return keys[action]; }

    /** Accion asignada a una tecla, o -1. Algunas teclas son fijas. */
    public int action(int code) {
        for (int i = 0; i < keys.length; i++) if (keys[i] == code) return i;
        if (code == 23 || code == 66 || code == 24) return SELECT; // centro, enter, volumen +
        if (code == 85 || code == 126 || code == 127) return PLAY;  // teclas multimedia
        return -1;
    }

    /** Asigna la tecla; la accion que la tenia recibe la tecla anterior (sin duplicados). */
    public void assign(int action, int code) {
        for (int i = 0; i < keys.length; i++) if (keys[i] == code) keys[i] = keys[action];
        keys[action] = code;
    }

    public void reset() { System.arraycopy(DEFAULTS, 0, keys, 0, keys.length); }

    public String write() {
        StringBuilder s = new StringBuilder();
        for (int k : keys) s.append(k).append(',');
        return s.toString();
    }

    public void read(String s) {
        String[] f = s.split(",");
        if (f.length != keys.length) return;
        int[] v = new int[keys.length];
        try {
            for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(f[i]);
        } catch (NumberFormatException e) {
            return;
        }
        System.arraycopy(v, 0, keys, 0, v.length);
    }
}

package com.mobilequest.ui;

import com.mobilequest.core.Panel;
import java.util.ArrayList;
import java.util.List;

/** Teclado virtual para escribir mirando. */
public final class Keyboard {
    private static final String[] LETTERS = {"1234567890", "qwertyuiop", "asdfghjklñ", "zxcvbnm,.?"};
    private static final String[] SYMBOLS = {"1234567890", "@#€_&-+()/", "*\"':;!=%<>", "áéíóúü¿¡$\\"};
    public boolean symbols, shift;

    public List<Panel> build(float azimuth) {
        List<Panel> l = new ArrayList<Panel>();
        String[] rows = symbols ? SYMBOLS : LETTERS;
        for (int r = 0; r < rows.length; r++)
            for (int i = 0; i < rows[r].length(); i++) {
                String ch = rows[r].substring(i, i + 1);
                if (shift) ch = ch.toUpperCase();
                key(l, azimuth, "k." + ch, ch, (i - 4.5f) * .145f, -.55f - r * .16f, .135f);
            }
        String[][] extra = {{"shift", "Mayus"}, {"sym", symbols ? "abc" : "#+="}, {"space", "Espacio"},
                {"del", "Borrar"}, {"enter", "Enter"}, {"mic", "Dictar"}, {"hide", "Ocultar"}};
        for (int i = 0; i < extra.length; i++)
            key(l, azimuth, "kb." + extra[i][0], extra[i][1], (i - 3) * .207f, -1.19f, .197f);
        return l;
    }

    private static void key(List<Panel> l, float az, String id, String t, float u, float y, float w) {
        Panel p = new Panel(id, t, "", 0, y, 1.6f, w, .14f);
        p.azimuth = az;
        p.u = u;
        l.add(p);
    }
}

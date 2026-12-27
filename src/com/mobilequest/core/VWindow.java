package com.mobilequest.core;

import java.util.ArrayList;
import java.util.List;

/** Una ventana flotante: geometria, estado y sus botones. */
public final class VWindow {
    public final String type; // youtube, browser, chatgpt, media, timer
    public float azimuth, y = 0.15f, distance = 2.4f, scale = 1f;
    public boolean minimized, pointer = true, cinema;

    public VWindow(String type) {
        this.type = type;
        if (type.equals("media")) pointer = false;
    }

    public boolean hasScreen() { return !type.equals("timer"); }
    public boolean isWeb() { return hasScreen() && !type.equals("media"); }

    public String title() {
        if (type.equals("youtube")) return "YouTube";
        if (type.equals("browser")) return "Navegador";
        if (type.equals("chatgpt")) return "ChatGPT";
        if (type.equals("media")) return "Reproductor";
        if (type.equals("maps")) return "Mapas";
        if (type.equals("wiki")) return "Wikipedia";
        if (type.equals("twitch")) return "Twitch";
        if (type.equals("tiktok")) return "TikTok";
        if (type.equals("translate")) return "Traductor";
        return "Temporizador";
    }

    public void resize(float f) { scale = Math.max(.6f, Math.min(1.8f, scale * f)); }
    public void push(float d) { distance = Math.max(1.6f, Math.min(4.5f, distance + d)); }

    private float contentW() { return hasScreen() ? 1.9f * scale : 1.2f * scale; }
    private float contentH() { return hasScreen() ? 1.069f * scale : 0.5f * scale; }

    /** Paneles de la ventana. timeText solo se usa en el temporizador. */
    public List<Panel> panels(boolean active, String timeText, String swText, boolean running, boolean swRunning) {
        List<Panel> l = new ArrayList<Panel>();
        float d = cinema ? 3.4f : distance, cy = cinema ? .25f : y;
        float w = cinema ? 4.2f : contentW(), h = cinema ? 2.36f : contentH();
        float top = cy + (minimized ? 0 : h / 2 + .1f);
        if (cinema) {
            add(l, "cinema", "Salir del cine", "", d, -.6f, cy - h / 2 - .2f, .6f, .2f);
            add(l, "playpause", "Play / Pausa", "", d, .1f, cy - h / 2 - .2f, .6f, .2f);
        } else {
            float tw = Math.max(w, 1.3f);
            add(l, "activate", (active ? "\u25cf " : "") + title(), "", d, -.35f, top, tw - .7f, .18f);
            add(l, "min", minimized ? "Abrir" : "Minimizar", "", d, tw / 2 - .5f, top, .34f, .18f);
            add(l, "close", "Cerrar", "", d, tw / 2 - .14f, top, .28f, .18f);
        }
        if (!minimized) {
            if (hasScreen()) {
                Panel s = add(l, "screen", title(), "", d, 0, cy, w, h);
                s.content = true;
                s.clickable = pointer && !cinema;
            } else {
                Panel t = add(l, "clock", timeText, "Cronometro " + swText, d, 0, cy, w, h);
                t.clickable = false;
            }
        }
        if (cinema || minimized) return l;
        String[][] bar;
        if (type.equals("timer"))
            bar = new String[][]{{"m1", "-1 min"}, {"p1", "+1 min"}, {"p5", "+5 min"},
                    {"tstart", running ? "Pausa" : "Iniciar"}, {"treset", "Reiniciar"},
                    {"sw", swRunning ? "Crono pausa" : "Crono"}, {"swreset", "Crono a 0"}};
        else if (type.equals("media"))
            bar = new String[][]{{"open", "Abrir archivo"}, {"playpause", "Play / Pausa"}, {"rew", "-10 s"},
                    {"ff", "+10 s"}, {"cinema", "Cine"}};
        else
            bar = new String[][]{{"back", "Atras"}, {"up", "Subir"}, {"down", "Bajar"},
                    {"keyboard", "Teclado"}, {"pointer", pointer ? "Puntero: si" : "Puntero: no"},
                    {"playpause", "Play / Pausa"}, {"external", "Abrir fuera"}, {"cinema", "Cine"}};
        row(l, bar, d, cy - h / 2 - .12f);
        row(l, new String[][]{{"move", "Mover"}, {"smaller", "Menor"}, {"bigger", "Mayor"},
                {"near", "Acercar"}, {"far", "Alejar"}}, d, cy - h / 2 - .31f);
        return l;
    }

    private void row(List<Panel> l, String[][] items, float d, float py) {
        float step = .27f;
        for (int i = 0; i < items.length; i++)
            add(l, items[i][0], items[i][1], "", d, (i - (items.length - 1) / 2f) * step, py, .25f, .17f);
    }

    private Panel add(List<Panel> l, String id, String title, String sub, float d, float u, float py, float w, float h) {
        Panel p = new Panel("w." + id, title, "", 0, py, d, w, h);
        p.azimuth = azimuth;
        p.u = u;
        p.subtitle = sub;
        p.window = this;
        l.add(p);
        return p;
    }
}

package com.mobilequest.ui;

import com.mobilequest.core.Panel;
import com.mobilequest.core.Controls;
import com.mobilequest.core.BlockWorld;
import com.mobilequest.core.TagGame;
import com.mobilequest.core.Arcade;
import com.mobilequest.core.Session;
import com.mobilequest.core.SceneObject;
import com.mobilequest.core.TargetGame;
import android.os.SystemClock;
import com.mobilequest.core.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Define las pantallas del menu y que hace cada boton. */
public final class Menus {
    public static final String[] THEMES = {"Azul neon", "Morado", "Verde tec", "Cyberpunk", "Minimalista", "Espacio", "Gamer", "Quest"};
    public static final String[] ENVS = {"Futurista", "Gamer", "Minimalista", "Espacio", "Cine", "Naturaleza", "Lab. IA"};
    public static final String[] QUALITY = {"Rendimiento", "Equilibrado", "Calidad"};

    public interface Host {
        void recenter();
        void toggleMode();
        String deviceInfo();
        String handStatus();
        void setHands(boolean on);
        AppCatalog catalog();
        void search();
        SceneObject selectedObject();
        String arStatus();
        boolean arOn();
        void arCommand(String cmd);
        void pickFile(String kind);
        String perfStatus();
        int learning();
        void learn(int action);
        void open(String type);
    }

    private final Settings s;
    private final Host host;
    private String screen = "home";
    private String notice = "";

    private final Screens screens;

    public Menus(Settings s, Host host) { this.s = s; this.host = host; screens = new Screens(s, host); }

    public TargetGame game() { return screens.game; }
    public BlockWorld blocks() { return screens.blocks; }
    public TagGame tag() { return screens.tag; }
    public Arcade arcade() { return screens.arcade; }
    public Session session() { return screens.session; }
    public boolean walking() { return screens.walking; }
    public void saveGames() { screens.save(); }
    /** "blocks", "tag" o null. */
    public String world() { return screen.equals("blocks") || screen.equals("tag") ? screen : null; }
    public boolean inPanelGame() { return screen.equals("arcade"); }
    public boolean inGame() { return (screen.equals("game") && screens.game.playing) || world() != null || inPanelGame(); }
    public boolean inLibrary() { return screen.equals("library"); }
    public void setQuery(String q) { screens.query = q; }

    public boolean atHome() { return screen.equals("home"); }
    public void home() { screen = "home"; notice = ""; }

    public List<Panel> build() {
        List<Panel> l = new ArrayList<Panel>();
        if (screen.equals("home")) {
            String[][] items = {
                {"apps", "Aplicaciones", "grid"}, {"games", "Juegos", "pad"}, {"youtube", "YouTube", "play"},
                {"browser", "Navegador", "globe"}, {"chatgpt", "ChatGPT / IA", "chat"},
                {"timer", "Temporizador", "timer"}, {"media", "Reproductor", "note"}, {"files", "Archivos", "folder"},
                {"camera", "Camara / AR", "camera"}, {"gallery", "Galeria", "image"},
                {"settings", "Ajustes", "gear"}, {"themes", "Personalizar", "palette"},
                {"info", "Mi movil", "phone"}};
            for (int i = 0; i < items.length; i++) {
                int row = i < 5 ? 0 : i < 10 ? 1 : 2;
                int col = row == 2 ? i - 10 + 1 : i % 5;
                Panel p = new Panel(items[i][0], items[i][1], items[i][2],
                        (col - 2) * 17f, 0.42f - row * 0.56f, 2.4f, 0.62f, 0.50f);
                l.add(p);
            }
            l.add(text("title", "MOBILE QUEST", notice.length() > 0 ? notice : "Mira un boton para abrirlo", 0, 1.02f, 2.2f, 0.42f));
        } else if (screen.equals("settings")) {
            l.add(text("title", "Ajustes", "", 0, 0.85f, 1.4f, 0.3f));
            l.add(button("dwell", "Tiempo de mirada", String.format(Locale.US, "%.1f s", s.dwell), "timer", -20, 0.3f));
            l.add(button("performance", "Rendimiento", s.autoQuality ? "Automatico" : QUALITY[s.quality], "gear", 0, 0.3f));
            l.add(button("controls", "Controles", "y accesibilidad", "pad", -39, 0f));
            l.add(button("distortion", "Correccion lente", s.distortion ? "Activada" : "Desactivada", "glasses", 20, 0.3f));
            l.add(button("lensMinus", "Lentes -", mm(), "minus", -20, -0.35f));
            l.add(button("lensPlus", "Lentes +", mm(), "plus", 0, -0.35f));
            l.add(button("hands", "Manos (camara)", s.hands ? host.handStatus() : "Desactivadas", "hand", 39, 0f));
            l.add(button("ipd", "Profundidad 3D", Math.round(s.ipd * 1000) + " mm", "eye", 20, -0.35f));
        } else if (screen.equals("controls")) {
            int wait = host.learning();
            l.add(text("title", "Controles", wait >= 0 ? "Pulsa el boton del mando para: " + Controls.NAMES[wait]
                    : "Elige una accion y pulsa un boton del mando", 0, 1.02f, 2.2f, .34f));
            for (int i = 0; i < Controls.NAMES.length; i++)
                l.add(button("key" + i, Controls.NAMES[i], "Tecla " + s.controls.key(i), "pad",
                        (i % 4 - 1.5f) * 19, i < 4 ? .48f : -.1f));
            l.add(button("keyreset", "Restaurar", "mando", "back", 28.5f, -.1f));
            l.add(button("gazeSelect", "Elegir mirando", onOff(s.gazeSelect), "eye", -28.5f, -.68f));
            l.add(button("pinch", "Sensibilidad pinza", new String[]{"Baja", "Media", "Alta"}[s.pinch], "hand", -9.5f, -.68f));
            l.add(button("pinchScroll", "Pinza y arrastrar", onOff(s.pinchScroll), "hand", 9.5f, -.68f));
            l.add(button("access", "Accesibilidad", "", "eye", 28.5f, -.68f));
            l.add(button("precise", "Manos: modelo", s.precise ? "Preciso" : "Rapido", "hand", -39, .48f));
            l.add(button("reach", "Alcance mano", new String[]{"Corto", "Medio", "Largo"}[s.reach], "hand", -39, -.1f));
        } else if (screen.equals("access")) {
            l.add(text("title", "Accesibilidad", "", 0, .9f, 1.4f, .3f));
            l.add(button("menuSize", "Tamano del menu", new String[]{"Normal", "Grande", "Muy grande"}[s.menuSize], "plus", -20, .3f));
            l.add(button("bigReticle", "Puntero grande", onOff(s.bigReticle), "target", 0, .3f));
            l.add(button("contrast", "Alto contraste", onOff(s.contrast), "palette", 20, .3f));
            l.add(button("calm", "Menos movimiento", onOff(s.calm), "globe", -10, -.35f));
            l.add(button("feedback", "Sonido y vibracion", onOff(s.feedback), "note", 10, -.35f));
        } else if (screen.equals("performance")) {
            l.add(text("title", "Rendimiento", host.perfStatus(), 0, .9f, 2.0f, .36f));
            l.add(button("auto", "Calidad automatica", onOff(s.autoQuality), "gear", -20, .25f));
            l.add(button("quality", "Calidad fija", s.autoQuality ? "(en automatico)" : QUALITY[s.quality], "gear", 0, .25f));
            l.add(button("saver", "Ahorro de bateria", s.saver ? "30 fps" : "Desactivado", "timer", 20, .25f));
        } else if (screen.equals("games")) {
            screens.arcadeMenu(l);
        } else if (screen.equals("vrapps")) {
            screens.vrApps(l);
        } else if (screen.equals("arcade")) {
            l.addAll(screens.arcade.panels());
        } else if (world() != null) {
            screens.worldHud(l, screen);
        } else if (screen.equals("library")) {
            screens.library(l);
        } else if (screen.equals("game")) {
            screens.games(l, SystemClock.elapsedRealtime());
        } else if (screen.equals("ar")) {
            screens.ar(l);
        } else if (screen.equals("envs")) {
            l.add(text("title", "Entornos", "Elige donde estar", 0, 0.9f, 1.4f, 0.36f));
            for (int i = 0; i < ENVS.length; i++)
                l.add(button("env" + i, ENVS[i], s.env == i ? "Activo" : "", "globe",
                        (i % 4 - 1.5f) * 19, i < 4 ? 0.3f : -0.35f));
        } else if (screen.equals("themes")) {
            l.add(text("title", "Personalizar", "Elige colores", 0, 0.9f, 1.4f, 0.36f));
            for (int i = 0; i < THEMES.length; i++)
                l.add(button("theme" + i, THEMES[i], s.theme == i ? "Activo" : "", "palette",
                        (i % 4 - 1.5f) * 19, i < 4 ? 0.3f : -0.35f));
            l.add(bar("envs", "Entornos", "globe", 0, -0.82f));
        } else {
            l.add(text("title", "Mi movil", "", 0, 0.8f, 1.4f, 0.3f));
            l.add(text("body", "", host.deviceInfo(), 0, 0.05f, 1.9f, 1.1f));
        }
        return l;
    }

    public void activate(String id) {
        notice = "";
        if (id.equals("back")) home();
        else if (id.equals("recenter")) host.recenter();
        else if (id.equals("mode")) host.toggleMode();
        else if (id.equals("settings") || id.equals("themes") || id.equals("envs") || id.equals("info")) screen = id;
        else if (id.equals("dwell")) s.dwell = s.dwell >= 3f ? 0.8f : s.dwell < 1.5f ? 1.5f : s.dwell < 2f ? 2f : 3f;
        else if (id.equals("quality")) s.quality = (s.quality + 1) % 3;
        else if (id.equals("distortion")) s.distortion = !s.distortion;
        else if (id.equals("lensMinus")) s.lensMm = Math.max(54, s.lensMm - 1);
        else if (id.equals("lensPlus")) s.lensMm = Math.min(74, s.lensMm + 1);
        else if (id.equals("hands")) { s.hands = !s.hands; host.setHands(s.hands); }
        else if (id.equals("ipd")) s.ipd = s.ipd >= 0.072f ? 0.052f : s.ipd + 0.004f;
        else if (id.equals("youtube") || id.equals("browser") || id.equals("chatgpt")
                || id.equals("media") || id.equals("timer")) host.open(id);
        else if (id.equals("controls") || id.equals("access") || id.equals("performance")) screen = id;
        else if (id.equals("auto")) s.autoQuality = !s.autoQuality;
        else if (id.equals("saver")) s.saver = !s.saver;
        else if (id.equals("keyreset")) s.controls.reset();
        else if (id.startsWith("key") && id.length() == 4) host.learn(id.charAt(3) - '0');
        else if (id.equals("gazeSelect")) s.gazeSelect = !s.gazeSelect;
        else if (id.equals("precise")) s.precise = !s.precise;
        else if (id.equals("reach")) s.reach = (s.reach + 1) % 3;
        else if (id.equals("pinch")) s.pinch = (s.pinch + 1) % 3;
        else if (id.equals("pinchScroll")) s.pinchScroll = !s.pinchScroll;
        else if (id.equals("menuSize")) s.menuSize = (s.menuSize + 1) % 3;
        else if (id.equals("bigReticle")) s.bigReticle = !s.bigReticle;
        else if (id.equals("contrast")) s.contrast = !s.contrast;
        else if (id.equals("calm")) s.calm = !s.calm;
        else if (id.equals("feedback")) s.feedback = !s.feedback;
        else if (id.equals("apps")) screen = "vrapps";
        else if (id.equals("lib.installed")) { screen = "library"; screens.openLibrary(0); host.catalog().reload(); }
        else if (id.equals("games") || id.equals("lib.play")) screen = "games";
        else if (id.startsWith("open.")) host.open(id.substring(5));
        else if (id.startsWith("play.")) {
            String g = id.substring(5);
            screens.walking = false;
            if (g.equals("dianas")) screen = "game";
            else if (g.equals("blocks")) screen = "blocks";
            else if (g.equals("tag")) { screen = "tag"; screens.tag.start(); }
            else { screen = "arcade"; screens.arcade.start(g); }
        }
        else if (id.equals("g.library")) { screen = "library"; screens.openLibrary(1); host.catalog().reload(); }
        else if (id.equals("camera")) screen = "ar";
        else if (id.equals("files") || id.equals("gallery")) host.pickFile(id);
        else if (id.startsWith("lib.") || id.startsWith("g.") || id.startsWith("ar.")
                || id.startsWith("hud.") || id.startsWith("a."))
            screens.activate(id, SystemClock.elapsedRealtime());
        else if (id.startsWith("env") && id.length() == 4) s.env = id.charAt(3) - '0';
        else if (id.startsWith("theme") && id.length() == 6) s.theme = id.charAt(5) - '0';
        s.save();
    }

    private static String onOff(boolean b) { return b ? "Activado" : "Desactivado"; }

    private String mm() { return Math.round(s.lensMm) + " mm"; }

    static Panel button(String id, String t, String sub, String icon, float az, float y) {
        Panel p = new Panel(id, t, icon, az, y, 2.4f, 0.74f, 0.54f);
        p.subtitle = sub;
        return p;
    }

    public static Panel bar(String id, String t, String icon, float az, float y) {
        return new Panel(id, t, icon, az, y, 2.3f, 0.62f, 0.38f);
    }

    static Panel text(String id, String t, String sub, float az, float y, float w, float h) {
        Panel p = new Panel(id, t, "", az, y, 2.5f, w, h);
        p.subtitle = sub;
        p.clickable = false;
        return p;
    }
}

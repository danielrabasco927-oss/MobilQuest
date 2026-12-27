package com.mobilequest.ui;

import com.mobilequest.core.*;
import java.util.List;

/** Pantallas de biblioteca, juego propio y realidad aumentada. */
final class Screens {
    private final Settings s;
    private final Menus.Host host;
    private int tab = Library.ALL, page;
    private boolean favoriteMode;
    String query = "";
    final BlockWorld blocks = new BlockWorld();
    final TagGame tag = new TagGame(System.nanoTime());
    final Arcade arcade = new Arcade(System.nanoTime());
    boolean walking;
    final Session session = new Session(blocks, tag);
    final TargetGame game = new TargetGame(System.nanoTime());

    Screens(Settings s, Menus.Host host) { this.s = s; this.host = host; game.best = s.bestScore; blocks.read(s.blocks); tag.best = s.bestTag; }

    void openLibrary(int t) { tab = t; page = 0; query = ""; favoriteMode = false; }

    void library(List<Panel> l) {
        AppCatalog c = host.catalog();
        List<Library.Entry> list = Library.filter(c.entries(), tab, query, s.favorites());
        int pages = Library.pages(list.size());
        page = Math.min(page, pages - 1);
        String[] tabs = {"Todas", "Juegos", "Favoritas", "VR"};
        for (int i = 0; i < 4; i++)
            l.add(Menus.bar("lib.tab" + i, (tab == i ? "\u25cf " : "") + tabs[i], "", (i - 1.5f) * 16, .72f));
        String head = !c.ready() ? "Cargando..." : list.size() + " apps  |  pagina " + (page + 1) + "/" + pages;
        if (query.length() > 0) head += "  |  \"" + query + "\"";
        l.add(Menus.text("title", favoriteMode ? "Toca para marcar favorita" : "Se abren FUERA de Mobile Quest",
                head, 0, 1.08f, 2.0f, .3f));
        for (int i = 0; i < Library.PER_PAGE && page * Library.PER_PAGE + i < list.size(); i++) {
            Library.Entry e = list.get(page * Library.PER_PAGE + i);
            Panel p = Menus.button("lib.app" + e.pkg, e.label, "", "", (i % 5 - 2) * 17, i < 5 ? .22f : -.34f);
            p.width = .62f; p.height = .5f;
            p.subtitle = (s.favorites().contains(e.pkg) ? "\u2605 " : "") + (e.vr ? "VR" : e.game ? "Juego" : "Externa");
            p.image = c.icon(e.pkg);
            l.add(p);
        }
        l.add(Menus.bar("lib.prev", "Anterior", "", -34, -.82f));
        l.add(Menus.bar("lib.search", query.length() > 0 ? "Quitar busqueda" : "Buscar", "", -17, -.82f));
        l.add(Menus.bar("lib.fav", favoriteMode ? "Favoritas: listo" : "Elegir favoritas", "", 0, -.82f));
        l.add(Menus.bar("lib.play", "Juegos VR", "pad", 17, -.82f));
        l.add(Menus.bar("lib.next", "Siguiente", "", 34, -.82f));
    }

    void games(List<Panel> l, long now) {
        if (!game.playing) {
            l.add(Menus.text("title", "Dianas", "Puntos: " + game.score + "   Record: " + game.best, 0, .7f, 1.6f, .45f));
            l.add(Menus.button("g.start", "Empezar", "30 segundos", "target", -12, 0));
            l.add(Menus.button("g.library", "Mis juegos", "instalados", "grid", 12, 0));
            return;
        }
        l.add(Menus.text("title", game.score + " puntos", game.secondsLeft(now) + " s", 0, 1.1f, 1f, .3f));
        Panel t = new Panel("g.hit" + game.shot, "", "target", game.azimuthDeg, game.y, 2.2f, .34f, .34f);
        l.add(t);
    }

    private static final String[][] GAMES = {
            {"blocks", "Bloques", "Construye en 3D", "grid"}, {"tag", "Pilla-bots", "Persigue robots", "target"},
            {"dianas", "Dianas", "Punteria", "target"}, {"meteor", "Meteoritos", "Destruyelos", "globe"},
            {"memory", "Parejas", "Memoria", "image"}, {"simon", "Secuencia", "Repite colores", "palette"},
            {"tictac", "Tres en raya", "Contra la maquina", "grid"}};

    void arcadeMenu(List<Panel> l) {
        l.add(Menus.text("title", "Juegos en VR", "Se juegan dentro de Mobile Quest", 0, .9f, 1.8f, .36f));
        for (int i = 0; i < GAMES.length; i++)
            l.add(Menus.button("play." + GAMES[i][0], GAMES[i][1], GAMES[i][2], GAMES[i][3],
                    (i % 4 - 1.5f) * 19, i < 4 ? .3f : -.35f));
        l.add(Menus.button("g.library", "Instalados", "se abren fuera", "phone", 28.5f, -.35f));
    }

    private static final String[][] WEB = {
            {"youtube", "YouTube", "play"}, {"browser", "Navegador", "globe"}, {"chatgpt", "ChatGPT", "chat"},
            {"maps", "Mapas", "target"}, {"wiki", "Wikipedia", "globe"}, {"twitch", "Twitch", "play"},
            {"tiktok", "TikTok", "note"}, {"translate", "Traductor", "chat"}, {"media", "Reproductor", "note"},
            {"timer", "Temporizador", "timer"}};

    void vrApps(List<Panel> l) {
        l.add(Menus.text("title", "Apps en VR", "Se abren en ventanas flotantes", 0, .9f, 1.8f, .36f));
        for (int i = 0; i < WEB.length; i++)
            l.add(Menus.button("open." + WEB[i][0], WEB[i][1], "", WEB[i][2], (i % 5 - 2) * 19, i < 5 ? .3f : -.35f));
        l.add(Menus.bar("lib.installed", "Apps instaladas (fuera)", "phone", 0, -.82f));
    }

    /** Botones de los juegos 3D. */
    void worldHud(List<Panel> l, String game) {
        boolean b = game.equals("blocks");
        String head = b ? (blocks.removing ? "Quitar" : "Poner: " + BlockWorld.NAMES[blocks.brush])
                : tag.playing() ? "Tu: " + tag.score + "  |  " + (session.guest() ? "Anfitrion: " + tag.hostScore
                : tag.rivals.isEmpty() ? "" : "Bots: " + tag.bestRival()) + "  |  " + (int) Math.ceil(tag.timeLeft) + " s"
                : "Fin: " + tag.score + "  |  Record: " + tag.best;
        l.add(Menus.text("title", head, session.status, 0, -.72f, 1.6f, .24f));
        Panel[] net = session.online() ? new Panel[]{Menus.bar("hud.leave", "Salir de la sala", "", 0, -1.45f)}
                : new Panel[]{Menus.bar("hud.host", "Crear sala", "", -9, -1.45f), Menus.bar("hud.join", "Unirse a sala", "", 9, -1.45f)};
        for (Panel p : net) { p.width = .66f; p.height = .22f; l.add(p); }
        List<Panel> h = new java.util.ArrayList<Panel>();
        h.add(Menus.bar("hud.walk", walking ? "Parar" : "Andar", "", -30, -1.15f));
        if (b) {
            h.add(Menus.bar("hud.mode", blocks.removing ? "Modo poner" : "Modo quitar", "", -15, -1.15f));
            h.add(Menus.bar("hud.brush", "Cambiar bloque", "", 0, -1.15f));
            if (!session.guest()) h.add(Menus.bar("hud.reset", "Mundo nuevo", "", 15, -1.15f));
        } else if (!session.guest()) h.add(Menus.bar("hud.again", "Otra partida", "", 0, -1.15f));
        h.add(Menus.bar("back", "Salir", "back", 30, -1.15f));
        for (Panel p : h) { p.width = .55f; p.height = .24f; l.add(p); }
    }

    void save() {
        if (!session.guest()) s.blocks = blocks.write(); // no pisar el mundo propio con el de otro
        s.bestTag = tag.best;
        s.save();
    }

    void ar(List<Panel> l) {
        SceneObject o = host.selectedObject();
        l.add(Menus.text("title", "Realidad aumentada", host.arStatus(), 0, .95f, 2.1f, .36f));
        l.add(Menus.button("ar.toggle", host.arOn() ? "Apagar camara" : "Encender camara", "", "camera", -32, -.02f));
        for (int i = 0; i < SceneObject.NAMES.length; i++)
            l.add(Menus.bar("ar.add" + i, "+ " + SceneObject.NAMES[i], "", (i - 2) * 16.5f, .42f));
        l.add(Menus.bar("ar.screen", "+ Pantalla", "", -12, -.02f));
        l.add(Menus.bar("ar.timer", "+ Temporizador", "", 5, -.02f));
        l.add(Menus.bar("ar.info", "+ Panel info", "", 22, -.02f));
        l.add(Menus.bar("ar.fill", "Imagen: llena/real", "", 0, -.85f));
        if (o != null) {
            String[][] b = {{"move", "Mover"}, {"turn", "Girar"}, {"bigger", "Mayor"}, {"smaller", "Menor"}, {"delete", "Borrar"}};
            for (int i = 0; i < b.length; i++)
                l.add(Menus.bar("ar." + b[i][0], b[i][1], "", (i - 2) * 16, -.48f));
        }
    }

    void activate(String id, long now) {
        if (id.startsWith("lib.tab")) { tab = id.charAt(7) - '0'; page = 0; }
        else if (id.startsWith("lib.app")) {
            String pkg = id.substring(7);
            if (favoriteMode) s.toggleFavorite(pkg); else host.catalog().launch(pkg);
        } else if (id.equals("lib.prev")) page = Math.max(0, page - 1);
        else if (id.equals("lib.next")) page++;
        else if (id.equals("lib.fav")) favoriteMode = !favoriteMode;
        else if (id.equals("lib.search")) {
            if (query.length() > 0) query = ""; else host.search();
            page = 0;
        } else if (id.equals("g.start")) game.start(now);
        else if (id.equals("hud.walk")) walking = !walking;
        else if (id.equals("hud.mode")) blocks.removing = !blocks.removing;
        else if (id.equals("hud.brush")) { blocks.brush = (blocks.brush + 1) % BlockWorld.NAMES.length; blocks.removing = false; }
        else if (id.equals("hud.reset")) { blocks.generate(); session.worldReset(); save(); }
        else if (id.equals("hud.host")) { save(); session.host(); tag.start(); }
        else if (id.equals("hud.join")) { save(); session.join(null); }
        else if (id.equals("hud.leave")) { session.leave(); tag.start(); }
        else if (id.equals("hud.again")) tag.start();
        else if (id.startsWith("a.")) arcade.activate(id.substring(2));
        else if (id.startsWith("g.hit")) game.hit(now);
        else if (id.startsWith("ar.")) host.arCommand(id.substring(3));
    }
}

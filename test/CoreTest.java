import com.mobilequest.core.*;

public class CoreTest {
    static int n;
    static void check(boolean ok, String what) { n++; if (!ok) throw new AssertionError(what); }
    static boolean near(float a, float b) { return Math.abs(a - b) < 1e-4f; }
    static boolean fwd(float[] m, float x, float y, float z) { return near(-m[2], x) && near(-m[5], y) && near(-m[8], z); }

    /** Mano sintetica: muneca abajo, dedos hacia arriba. */
    static float[] hand(boolean pinch, boolean fist) {
        float[] p = new float[63];
        p[0] = .5f; p[1] = .9f;
        for (int f = 0; f < 5; f++)
            for (int k = 1; k <= 4; k++) {
                int i = f * 4 + k;
                float len = .1f * k;
                if (fist && f > 0 && k == 4) len = .15f;
                if (fist && f > 0 && k == 3) len = .22f;
                p[3 * i] = .3f + f * .1f; p[3 * i + 1] = .9f - len;
            }
        p[12] = .12f; // pulgar separado
        p[27] = .5f; p[28] = .65f; // punto 9: base del corazon
        if (pinch) { p[12] = p[24] + .02f; p[13] = p[25]; }
        return p;
    }

    public static void main(String[] args) throws Exception {
        float[] m = new float[9], o = new float[9];
        // Movil vertical en horizontal (ROTATION_90): su borde +X apunta arriba, pantalla al sur (usuario mira al norte).
        float[] dev = {0, -1, 0,  0, 0, -1,  1, 0, 0};
        HeadMath.cameraToScene(dev, 1, m);
        check(fwd(m, 0, 0, -1), "frente");
        check(near(m[0], 1) && near(m[4], 1), "derecha y arriba rot90");
        // La otra horizontal (ROTATION_270): +X apunta abajo.
        float[] dev3 = {0, 1, 0,  0, 0, -1,  -1, 0, 0};
        HeadMath.cameraToScene(dev3, 3, m);
        check(fwd(m, 0, 0, -1) && near(m[0], 1) && near(m[4], 1), "rot270");
        // Recentrar desde cualquier guinada deja la vista al frente.
        for (float y = -3; y <= 3; y += 0.5f) {
            HeadMath.fromYawPitch(y, 0, m);
            check(near(HeadMath.yawOf(m), y), "yaw " + y);
            HeadMath.recenter(m, HeadMath.yawOf(m), o);
            check(fwd(o, 0, 0, -1) && near(o[0], 1), "recentrar " + y);
        }
        HeadMath.fromYawPitch(0, 0.5f, m);
        check(-m[5] > 0, "pitch positivo mira arriba");

        Panel p = new Panel("a", "a", "", 30, 0, 2, 0.5f, 0.5f);
        check(near(p.hit(0.5f, 0, -0.8660254f), 2), "impacto en el centro");
        check(p.hit(0, 0, -1) < 0 && p.hit(-0.5f, 0, 0.866f) < 0, "fallo fuera o detras");

        GazeSelector g = new GazeSelector();
        int fired = 0;
        for (int i = 0; i < 100; i++) if (g.update(p, 0, 0, -1, 0.1f, 1.5f) != null) fired++;
        check(fired == 1, "mantener la mirada activa solo una vez");
        g.update(null, 0, 0, -1, 0.1f, 1.5f);
        for (int i = 0; i < 20; i++) if (g.update(p, 0, 0, -1, 0.1f, 1.5f) != null) fired++;
        check(fired == 2, "se rearma al apartar la vista");
        Countdown c = new Countdown();
        c.add(-240000, 0); c.toggle(0);
        check(c.left(30000) == 30000 && !c.finished(59999), "cuenta atras");
        check(c.finished(60000) && !c.finished(61000), "avisa una sola vez");
        c.reset(); check(c.left(0) == 60000, "reinicia a la duracion elegida");
        c.toggleStopwatch(1000); c.toggleStopwatch(4000);
        check(c.stopwatch(9000) == 3000, "cronometro en pausa");
        check(Countdown.format(65000).equals("01:05") && Countdown.format(3600000).equals("1:00:00"), "formato");

        // Los botones de cada ventana no se solapan entre si, en ningun tamano.
        for (String type : new String[]{"youtube", "browser", "chatgpt", "media", "timer"})
            for (float sc : new float[]{.6f, 1f, 1.8f}) {
                VWindow w = new VWindow(type); w.scale = sc;
                java.util.List<Panel> l = w.panels(true, "05:00", "00:00", false, false);
                for (Panel a : l) for (Panel b : l)
                    if (a != b) check(Math.abs(a.u - b.u) * 2 >= a.width + b.width - .001f
                            || Math.abs(a.y - b.y) * 2 >= a.height + b.height - .001f,
                            type + " " + sc + " solapa " + a.id + " " + b.id);
            }
        VWindow w = new VWindow("browser");
        for (Panel q : w.panels(true, "", "", false, false))
            if (q.content) {
                check(q.hit(0, q.y / 2.4f, -1) > 0 || q.hit(0, 0, -1) > 0, "impacto pantalla");
                q.hit(0, 0, -1);
                check(near(q.hitX, .5f) && q.hitY > .5f && q.hitY < .7f, "coordenadas del toque");
                GazeSelector gs = new GazeSelector();
                int clicks = 0;
                for (int i = 0; i < 40; i++) {
                    float a = i * .06f; // la mirada se mueve ~3.4 grados por paso
                    if (gs.update(q, (float) Math.sin(a), 0, -(float) Math.cos(a), .1f, 1f) != null) clicks++;
                }
                check(clicks == 0, "no hace clic mientras la mirada se mueve");
            }
        GazeSelector kg = new GazeSelector();
        Panel ka = new Panel("k.a", "a", "", 0, 0, 2, .1f, .1f), kb = new Panel("k.b", "b", "", 5, 0, 2, .1f, .1f);
        int keys = 0;
        for (int i = 0; i < 20; i++) if (kg.update(ka, 0, 0, -1, .1f, 1f) != null) keys++;
        for (int i = 0; i < 20; i++) if (kg.update(kb, .0872f, 0, -.9962f, .1f, 1f) != null) keys++;
        check(keys == 2, "teclas contiguas sin apartar la vista");
        HandGestures hg = new HandGestures();
        float[] open = hand(false, false), pinch = hand(true, false), fist = hand(false, true);
        int pinches = 0, fists = 0;
        for (int i = 0; i < 10; i++) check(hg.update(open, 1, .05f) == HandGestures.NONE, "mano abierta");
        for (int i = 0; i < 20; i++) if (hg.update(pinch, 1, .05f) == HandGestures.PINCH) pinches++;
        check(pinches == 1, "pinza selecciona una vez");
        hg.update(open, 1, .05f);
        for (int i = 0; i < 5; i++) if (hg.update(pinch, 1, .05f) == HandGestures.PINCH) pinches++;
        check(pinches == 2, "soltar y repetir pinza");
        for (int i = 0; i < 30; i++) {
            int gr = hg.update(fist, 1, .05f);
            if (gr == HandGestures.FIST) fists++;
            check(gr != HandGestures.PINCH, "el puno no es pinza");
        }
        check(fists == 1, "puno una sola vez");
        float[] r = new float[3];
        HandGestures.ray(.5f, .5f, 1.33f, 65, 1, r);
        check(near(r[2], -1), "centro al frente");
        HandGestures.ray(.9f, .1f, 1.33f, 65, 1, r);
        check(r[0] > 0 && r[1] > 0, "arriba a la derecha");
        java.util.List<Library.Entry> apps = new java.util.ArrayList<Library.Entry>();
        for (int i = 0; i < 23; i++) apps.add(new Library.Entry("p" + i, i == 0 ? "C\u00e1mara" : "App " + i, i % 2 == 1, i == 3));
        java.util.Set<String> fav = new java.util.HashSet<String>(java.util.Arrays.asList("p2", "p5"));
        check(Library.filter(apps, Library.ALL, "camara", fav).size() == 1, "buscar sin acentos");
        check(Library.filter(apps, Library.GAMES, "", fav).size() == 11, "juegos");
        check(Library.filter(apps, Library.FAVORITES, "", fav).size() == 2, "favoritas");
        check(Library.filter(apps, Library.VR, "", fav).size() == 1, "vr");
        check(Library.pages(23) == 3 && Library.pages(0) == 1 && Library.pages(10) == 1, "paginas");
        TargetGame game = new TargetGame(1);
        game.start(0);
        for (int i = 0; i < 100; i++) {
            float before = game.azimuthDeg;
            game.hit(1000);
            check(Math.abs(game.azimuthDeg) <= 45 && Math.abs(game.azimuthDeg - before) >= 15, "diana separada");
        }
        game.hit(TargetGame.LENGTH + 1);
        check(game.score == 100 && game.update(TargetGame.LENGTH) && !game.update(TargetGame.LENGTH + 5) && game.best == 100, "fin");
        SceneObject so = new SceneObject(0, .5f);
        so.aim(0, -.6f, -.8f);
        check(so.y == -1.2f && near(so.distance, 1.6f) && near(so.azimuth, 0), "colocar en el suelo");
        java.util.List<SceneObject> one = new java.util.ArrayList<SceneObject>();
        one.add(so);
        java.util.List<SceneObject> back = SceneObject.read(SceneObject.write(one) + "basura;9,0,0,0,0,0;");
        check(back.size() == 1 && near(back.get(0).distance, so.distance), "guardar objetos");
        Controls k = new Controls();
        check(k.action(96) == Controls.SELECT && k.action(24) == Controls.SELECT && k.action(5) == -1, "teclas por defecto");
        k.assign(Controls.MENU, 96);
        check(k.action(96) == Controls.MENU && k.action(99) == Controls.SELECT, "reasignar intercambia");
        Controls k2 = new Controls(); k2.read(k.write()); k2.read("x,y"); k2.read("a,b,c,d,e,f,g");
        check(k2.action(96) == Controls.MENU, "guardar mando");
        java.util.List<Panel> grid = new java.util.ArrayList<Panel>();
        Panel g0 = new Panel("0", "", "", 0, 0, 2, .3f, .3f), g1 = new Panel("1", "", "", 17, 0, 2, .3f, .3f),
                g2 = new Panel("2", "", "", 34, 0, 2, .3f, .3f), g3 = new Panel("3", "", "", 0, -.6f, 2, .3f, .3f);
        java.util.Collections.addAll(grid, g0, g1, g2, g3);
        check(Focus.next(grid, 0, 0, 1, 0) == g1 && Focus.next(grid, 0, 0, 0, -1) == g3, "cruceta");
        check(Focus.next(grid, 0, 0, -1, 0) == null, "sin boton a la izquierda");
        Performance pf = new Performance();
        boolean down = false;
        for (int i = 0; i < 200; i++) down |= pf.frame(.05f, 60); // 20 fps
        check(down && pf.level == 0 && pf.fps == 20, "baja calidad");
        for (int i = 0; i < 60 * 46 + 60; i++) pf.frame(1f / 60, 60);
        check(pf.level == 1, "sube tras estar estable");
        BlockWorld bw = new BlockWorld();
        float ey = bw.feet() + 3.2f;
        check(bw.use(bw.x, ey, bw.z, 0, -.7071f, -.7071f), "poner bloque");
        int[] hit = bw.ray(bw.x, ey, bw.z, 0, -.7071f, -.7071f);
        check(hit != null && hit[1] == 1 && bw.get(hit[0], 1, hit[2]) == 4, "bloque de madera puesto");
        bw.removing = true;
        check(bw.use(bw.x, ey, bw.z, 0, -.7071f, -.7071f) && bw.get(hit[0], 1, hit[2]) == 0, "quitar bloque");
        check(!bw.use(bw.x, ey, bw.z, 0, -1, 0), "el suelo no se quita");
        BlockWorld bw2 = new BlockWorld(); bw.set(1, 2, 1, 7); bw2.read(bw.write());
        check(bw2.get(1, 2, 1) == 7, "guardar mundo");
        for (int i = 0; i < 200; i++) bw.move(-.1f, 0);
        check(bw.x >= .29f, "no se sale");
        TagGame tg = new TagGame(2);
        tg.x = tg.bx[0]; tg.z = tg.bz[0];
        check(tg.update(.01f) && tg.score >= 1, "pillar");
        for (int i = 0; i < 2000; i++) tg.update(.05f);
        check(!tg.playing() && tg.best == tg.score, "fin de partida");
        for (int i = 0; i < TagGame.BOTS; i++) check(Math.hypot(tg.bx[i], tg.bz[i]) < TagGame.RADIUS + .5f, "robots dentro");
        Arcade ar = new Arcade(3);
        for (String gn : new String[]{"memory", "tictac", "simon", "meteor"}) {
            ar.start(gn);
            for (int i = 0; i < 400; i++) {
                ar.update(.1f);
                java.util.List<Panel> ps = ar.panels();
                Panel pick = ps.get((i * 7) % ps.size());
                if (pick.clickable && !pick.id.equals("a.new")) ar.activate(pick.id.substring(2));
            }
            check(!ar.panels().isEmpty(), gn);
        }
        TagGame solo = new TagGame(4);
        solo.fillRivals(0);
        check(solo.rivals.size() == 2, "dos bots a solas");
        for (int i = 0; i < 1200; i++) solo.update(.05f);
        check(solo.bestRival() > 0, "los bots juegan");
        solo.fillRivals(3); check(solo.rivals.isEmpty(), "las personas sustituyen a los bots");

        BlockWorld hw = new BlockWorld(), gw = new BlockWorld();
        TagGame ht = new TagGame(5), gt = new TagGame(6);
        Session hs = new Session(hw, ht), gs = new Session(gw, gt);
        gw.set(2, 2, 2, 8);
        hw.set(3, 2, 3, 7);
        hs.host();
        check(hs.online(), "crear sala");
        gs.join("127.0.0.1");
        for (int i = 0; i < 100 && gw.get(3, 2, 3) != 7; i++) { hs.update(.1f, "tag"); gs.update(.1f, "tag"); Thread.sleep(20); }
        check(gw.get(3, 2, 3) == 7 && gw.get(2, 2, 2) == 0, "el invitado recibe el mundo");
        gs.blockChanged(new int[]{4, 2, 4, 3});
        hs.blockChanged(new int[]{5, 2, 5, 2}); hw.set(5, 2, 5, 2);
        gt.remote = true;
        gt.x = ht.bx[1]; gt.z = ht.bz[1];
        for (int i = 0; i < 40; i++) { hs.update(.1f, "tag"); gs.update(.1f, "tag"); Thread.sleep(20); }
        check(hw.get(4, 2, 4) == 3 && gw.get(5, 2, 5) == 2, "bloques en ambos");
        check(gt.score >= 1, "el invitado puntua");
        check(hs.players.size() == 1 && gs.players.size() == 1, "se ven entre si");
        gs.leave();
        check(gw.get(2, 2, 2) == 8, "recupera su mundo");
        for (int i = 0; i < 50 && !hs.players.isEmpty(); i++) { hs.update(.1f, "tag"); Thread.sleep(20); }
        check(hs.players.isEmpty(), "salida detectada");
        hs.leave();
        Session other = new Session(new BlockWorld(), new TagGame(1));
        other.join("127.0.0.1");
        for (int i = 0; i < 100 && other.online(); i++) { other.update(.1f, ""); Thread.sleep(50); }
        check(!other.online(), "sin sala");
        OneEuro oe = new OneEuro(1.2f, 6f);
        float min = 1, max = 0;
        for (int i = 0; i < 100; i++) {
            float v = oe.filter(.5f + (i % 2 == 0 ? .006f : -.006f), 1 / 20f);
            if (i > 20) { min = Math.min(min, v); max = Math.max(max, v); }
        }
        check(max - min < .006f, "reduce el temblor");
        float fast = 0;
        for (int i = 0; i < 8; i++) fast = oe.filter(.9f, 1 / 20f);
        check(Math.abs(fast - .9f) < .03f, "sigue movimientos rapidos");
        Panel near1 = new Panel("m", "", "", 0, 0, 2, .2f, .2f);
        check(Focus.nearest(java.util.Arrays.asList(near1), (float) Math.toRadians(5), 0, 3.5f) == near1
                && Focus.nearest(java.util.Arrays.asList(near1), (float) Math.toRadians(15), 0, 3.5f) == null, "iman");
        float[] side = hand(true, false);
        side[3 * 4 + 2] = .2f; // juntos en la imagen pero separados en profundidad
        HandGestures hz = new HandGestures();
        int fake = 0;
        for (int i = 0; i < 20; i++) if (hz.update(side, 1, .05f) == HandGestures.PINCH) fake++;
        check(fake == 0, "sin pinza falsa por perspectiva");
        System.out.println("Pruebas OK: " + n);
    }
}

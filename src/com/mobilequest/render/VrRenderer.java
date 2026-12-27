package com.mobilequest.render;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.opengl.GLES11Ext;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.Surface;
import com.mobilequest.ui.AppHost;
import com.mobilequest.ui.AppCatalog;
import com.mobilequest.ui.HandTracker;
import com.mobilequest.ui.Keyboard;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import com.mobilequest.core.*;
import com.mobilequest.ui.Menus;
import com.mobilequest.ui.PanelPainter;
import com.mobilequest.core.Session;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Bucle de render. Todo el estado de UI vive en el hilo GL. */
public final class VrRenderer implements GLSurfaceView.Renderer {
    private static final float[] QUALITY_SCALE = {0.55f, 0.75f, 1.0f};
    private static final float NEAR = 0.05f, FAR = 40f;

    private final Settings settings;
    private final HeadTracker tracker;
    private final Menus menus;
    private final float xdpi;
    public volatile int displayRotation = 1;

    private final Room room = new Room();
    private final GazeSelector gaze = new GazeSelector();
    private List<Panel> panels = new ArrayList<Panel>();
    private final World world = new World();
    /** Objetivo invisible: mirar quieto al mundo 3D actua sobre el. */
    private final Panel worldTarget = new Panel("world", "", "", 0, 0, 1, 1, 1);
    { worldTarget.content = true; }
    private float walkStick, hudYaw;
    private final Performance perf = new Performance();
    private int[] order = new int[0];
    private final float[] m2 = new float[16], tmp = new float[16];
    private int tPos, tUv, tMvp, tGlow, cPos, cColor, cMvp, eMvp, eTex, lCenter, lAspect, lScale, lTan, lK;
    private long frameStart;
    private float turnRate, turn, scrollRate, scrollWait, heatWait;
    private boolean hot;
    private Panel focus;
    private float fx0, fy0, fz0;
    private int learning = -1;
    private Panel pinchOn;
    private float pinchY, pinchHitX, pinchHitY;
    private Feedback feedback;
    private final List<int[]> textures = new ArrayList<int[]>();
    private final Map<String, int[]> cache = new HashMap<String, int[]>();

    private static final class Tex {
        int id;
        SurfaceTexture st;
        Surface surface;
        final float[] matrix = new float[16];
        volatile boolean fresh;
    }
    private final AppHost apps;
    private final List<VWindow> windows = new ArrayList<VWindow>();
    private final Map<String, Tex> screens = new HashMap<String, Tex>();
    private final Keyboard keyboard = new Keyboard();
    private final Countdown timer = new Countdown();
    private ToneGenerator tone;
    private VWindow active, keyboardFor, moving;
    public volatile int maxWindows = 3;
    private boolean menuVisible = true, alarm;
    private long alarmUntil, lastSecond, nextBeep;
    private float age, time, stillTime, sx, sy, sz, menuYaw;
    private int extProg;
    private HandTracker hands;
    private long handSample;
    private float magnetX, magnetY, magnetZ;
    private boolean magnet;
    private final HandGestures gestures = new HandGestures();
    private final float[] handPts = new float[63], handRay = new float[3];
    private float handAspect, handGrace;
    private Panel pointed;
    private final Passthrough camera = new Passthrough();
    private Models models;
    private List<SceneObject> objects;
    private SceneObject selected, placing;
    private boolean arWanted, searching;
    private String arMessage = "Camara apagada";
    private int appsVersion;
    private AppCatalog catalog;
    /** Direccion a la que se apunta: la mano si se ve, si no la mirada. */
    private float px, py, pz = -1;
    private boolean dirty = true;
    private int builtTheme = -1, builtQuality = -1, builtEnv = -1;

    private int colorProg, texProg, lensProg, width, height;
    private final int[] fbo = new int[1], fboTex = new int[1], fboDepth = new int[1];
    private int fboW, fboH;

    private final float[] dev = new float[9], raw = new float[9], head = new float[9];
    private final float[] view = new float[16], proj = new float[16], eye = new float[16], mvp = new float[16], model = new float[16];
    private float manualYaw, manualPitch, yawOffset;
    private boolean needRecenter = true;
    private long last;
    private final FloatBuffer fullQuad = Gl.buffer(new float[]{-1, -1, 1, -1, -1, 1, 1, 1});
    private final FloatBuffer unitQuad = Gl.buffer(new float[]{-.5f, -.5f, 0, 0, 1, .5f, -.5f, 0, 1, 1, -.5f, .5f, 0, 0, 0, .5f, .5f, 0, 1, 0});
    private final float[] ringData = new float[7 * 2 * 49];
    private final FloatBuffer ringBuf = Gl.buffer(ringData);

    public VrRenderer(Settings s, HeadTracker t, Menus m, float xdpi, AppHost apps) {
        this.apps = apps; settings = s;
        objects = SceneObject.read(s.objects); tracker = t; menus = m; this.xdpi = xdpi;
    }

    public interface Feedback { void play(); }
    public void setFeedback(Feedback f) { feedback = f; }
    public int learning() { return learning; }
    public void learn(int action) { learning = action; dirty = true; }
    public String perfStatus() {
        return perf.fps + " fps  |  calidad " + Menus.QUALITY[quality()] + (hot ? "  |  movil caliente" : "");
    }

    private int quality() { return hot ? 0 : settings.autoQuality ? perf.level : settings.quality; }

    public void setHot(boolean h) { if (h != hot) { hot = h; dirty = true; } }

    /** Tecla del mando. Devuelve false si no se usa. */
    public boolean key(int code) {
        if (learning >= 0) {
            if (code != 4) settings.controls.assign(learning, code); // 4 = Atras del sistema: cancela
            learning = -1;
            settings.save();
            dirty = true;
            return true;
        }
        if (code >= 19 && code <= 22) { // cruceta
            navigate(code == 21 ? -1 : code == 22 ? 1 : 0, code == 19 ? 1 : code == 20 ? -1 : 0);
            return true;
        }
        switch (settings.controls.action(code)) {
            case Controls.SELECT: select(); return true;
            case Controls.RECENTER: recenter(); return true;
            case Controls.MENU: toggleMenu(); return true;
            case Controls.PLAY: if (active != null) apps.command(active.type, "playpause"); return true;
            case Controls.UP: if (active != null && active.hasScreen()) apps.scroll(active.type, -1); return true;
            case Controls.DOWN: if (active != null && active.hasScreen()) apps.scroll(active.type, 1); return true;
            default: return false; // Atras lo gestiona la actividad
        }
    }

    /** Palancas, de -1 a 1: la izquierda gira la vista, la derecha desplaza la pagina. */
    public void sticks(float x, float scroll, float forward) {
        walkStick = Math.abs(forward) < .25f ? 0 : -forward;
        turnRate = Math.abs(x) < .2f ? 0 : x;
        scrollRate = Math.abs(scroll) < .5f ? 0 : scroll;
    }

    private void navigate(int dx, int dy) {
        float yaw = (float) Math.atan2(px, -pz), pitch = (float) Math.asin(Math.max(-1, Math.min(1, py)));
        if (focus != null) { yaw = Focus.yaw(focus); pitch = Focus.pitch(focus); }
        Panel p = Focus.next(panels, yaw, pitch, dx, dy);
        if (p == null) return;
        focus = p;
        fx0 = -head[2]; fy0 = -head[5]; fz0 = -head[8];
    }

    /** Con foco de cruceta el puntero va al boton; al mover la cabeza se suelta. */
    private void applyFocus() {
        if (focus == null) return;
        Panel now = null;
        for (Panel p : panels) if (same(p, focus)) now = p;
        if (now == null || -head[2] * fx0 - head[5] * fy0 - head[8] * fz0 < Math.cos(Math.toRadians(8))) {
            focus = null;
            return;
        }
        focus = now;
        float yaw = Focus.yaw(now), pitch = Focus.pitch(now);
        px = (float) (Math.sin(yaw) * Math.cos(pitch));
        py = (float) Math.sin(pitch);
        pz = (float) (-Math.cos(yaw) * Math.cos(pitch));
    }

    /** Libera memoria si el sistema lo pide: deja solo la ventana activa. */
    public void trimMemory() {
        for (VWindow w : new ArrayList<VWindow>(windows)) if (w != active) close(w);
    }

    public void release() {
        menus.session().leave(); if (tone != null) { tone.release(); tone = null; } }

    public void setHandTracker(HandTracker h) { hands = h; }
    public void setCatalog(AppCatalog c) { catalog = c; }
    public Passthrough passthrough() { return camera; }
    public SceneObject selectedObject() { return selected; }
    public boolean arOn() { return camera.running(); }
    public String arStatus() { return arMessage; }

    /** El teclado escribe en el buscador de la biblioteca. */
    public void search() { searching = true; searchText = ""; keyboardFor = null; dirty = true; }
    private String searchText = "";

    public void arEnable(boolean on) {
        arWanted = on;
        if (!on) {
            camera.stop();
            camera.wantFrames = false;
            if (hands != null) hands.setFrames(null);
            arMessage = "Camara apagada";
        }
        dirty = true;
    }

    private void startCamera() {
        // La camara del detector de manos tiene que soltarse antes.
        if (hands != null && settings.hands) {
            camera.wantFrames = true;
            hands.setFrames(new HandTracker.Frames() {
                @Override public String jpeg() { return camera.jpeg(); }
            });
        }
        if (camera.start(displayRotation)) {
            arMessage = "Sin ARCore: los objetos siguen el giro, no tus pasos";
            arWanted = true;
            cameraRetries = 0;
        } else if (++cameraRetries > 4) {
            arEnable(false);
            cameraFailed = true;
            arMessage = "No se pudo abrir la camara";
            cameraRetries = 0;
        } else cameraWait = .5f;
        dirty = true;
    }
    private int cameraRetries;
    private float cameraWait;
    private boolean cameraFailed;

    /** Hilo GL. Al volver a la app (o tras dar el permiso) se intenta abrir la camara otra vez. */
    public void retryCamera() { cameraFailed = false; cameraRetries = 0; }

    public void arCommand(String cmd) {
        if (cmd.equals("fill")) {
            settings.fillView = !settings.fillView; settings.save(); dirty = true;
        } else if (cmd.equals("toggle")) {
            if (camera.running() || arWanted) {
                settings.seeThrough = false; settings.save(); arEnable(false);
            }
            else { settings.seeThrough = true; settings.save(); retryCamera(); arWanted = true; cameraWait = settings.hands ? .6f : 0; arMessage = "Abriendo camara..."; }
        } else if (cmd.startsWith("add")) {
            if (objects.size() >= 12) { arMessage = "Maximo 12 objetos"; return; }
            selected = new SceneObject(cmd.charAt(3) - '0', HeadMath.yawOf(head) + (objects.size() % 3 - 1) * .45f);
            objects.add(selected);
        } else if (cmd.equals("screen")) open("media");
        else if (cmd.equals("timer")) open("timer");
        else if (cmd.equals("info")) menus.activate("info");
        else if (selected != null) {
            if (cmd.equals("move")) { placing = selected; stillTime = 0; }
            else if (cmd.equals("turn")) selected.turn = (selected.turn + 45) % 360;
            else if (cmd.equals("bigger")) selected.resize(1.2f);
            else if (cmd.equals("smaller")) selected.resize(1 / 1.2f);
            else if (cmd.equals("delete")) { objects.remove(selected); selected = null; }
        }
        saveObjects();
    }

    private void saveObjects() { settings.objects = SceneObject.write(objects); settings.save(); }

    // --- Entradas (llamar con GLSurfaceView.queueEvent) ---
    public void recenter() { menuYaw = 0; dirty = true; needRecenter = true; manualYaw = manualPitch = turn = 0; }

    public void drag(float dx, float dy) {
        manualYaw -= dx * 0.004f;
        manualPitch = Math.max(-1.3f, Math.min(1.3f, manualPitch + dy * 0.004f));
    }

    /** Boton fisico (mando, volumen o toque con gafas): activa lo que se mira. */
    public void select() {
        applyFocus();
        float x = px, y = py, z = pz;
        if (moving != null) { drop(); gaze.lock(x, y, z); return; }
        if (placing != null) { dropObject(); gaze.lock(x, y, z); return; }
        Panel p = pick(x, y, z);
        if (p == null && menus.world() != null) { gaze.lock(x, y, z); useWorld(); return; }
        // Con boton fisico el contenido se puede pulsar aunque el puntero este apagado.
        if (p != null && (p.clickable || p.content)) {
            gaze.lock(x, y, z);
            activate(p);
        }
    }

    public void tap(float x, float y) {
        if (settings.vr) { select(); return; }
        if (moving != null) { drop(); return; }
        if (placing != null) { dropObject(); return; }
        float th = (float) Math.tan(Math.toRadians(35)), aspect = width / (float) height;
        float cx = (2 * x / width - 1) * th * aspect, cy = (1 - 2 * y / height) * th;
        float dx = head[0] * cx + head[1] * cy - head[2];
        float dy = head[3] * cx + head[4] * cy - head[5];
        float dz = head[6] * cx + head[7] * cy - head[8];
        float n = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        Panel p = pick(dx / n, dy / n, dz / n);
        if (p == null && menus.world() != null) { px = dx / n; py = dy / n; pz = dz / n; useWorld(); return; }
        if (p != null && (p.clickable || p.content)) activate(p);
    }

    /** Boton Atras: cierra lo de encima. Devuelve false si ya no queda nada. */
    public boolean back() {
        dirty = true;
        if (moving != null) drop();
        else if (placing != null) dropObject();
        else if (searching) searching = false;
        else if (keyboardFor != null) keyboardFor = null;
        else if (cinema() != null) cinema().cinema = false;
        else if (!menus.atHome()) menus.home();
        else if (menuVisible && !windows.isEmpty()) menuVisible = false;
        else if (active != null) close(active);
        else return false;
        return true;
    }

    public void open(String type) {
        VWindow w = find(type);
        if (w == null) {
            if (windows.size() >= maxWindows) close(windows.get(0));
            w = new VWindow(type);
            settings.loadWindow(w);
            float base = HeadMath.yawOf(head);
            if (Math.abs(base) < .8f) base = 0; // cerca del frente: centrada
            float[] offsets = {0, -48, 48, -96, 96};
            for (float o : offsets) {
                w.azimuth = base + (float) Math.toRadians(o);
                if (free(w.azimuth)) break;
            }
            windows.add(w);
            if (w.hasScreen()) createScreen(w);
        }
        w.minimized = false;
        active = w;
        menuVisible = false;
        menus.home();
        dirty = true;
    }

    private boolean free(float az) {
        for (VWindow w : windows)
            if (Math.cos(w.azimuth - az) > Math.cos(Math.toRadians(35))) return false;
        return true;
    }

    private VWindow find(String type) {
        for (VWindow w : windows) if (w.type.equals(type)) return w;
        return null;
    }

    private VWindow cinema() {
        for (VWindow w : windows) if (w.cinema) return w;
        return null;
    }

    private void close(VWindow w) {
        settings.saveWindow(w);
        windows.remove(w);
        if (keyboardFor == w) keyboardFor = null;
        if (moving == w) moving = null;
        if (active == w) active = windows.isEmpty() ? null : windows.get(windows.size() - 1);
        if (w.hasScreen()) {
            apps.close(w.type);
            Tex t = screens.remove(w.type);
            if (t != null) release(t);
        }
        if (windows.isEmpty()) { menuVisible = true; menuYaw = 0; }
        dirty = true;
    }

    private static void release(Tex t) {
        t.surface.release();
        t.st.release();
        GLES20.glDeleteTextures(1, new int[]{t.id}, 0);
    }

    private void createScreen(VWindow w) {
        boolean low = quality() == 0 || maxWindows < 3;
        int pw = low ? 960 : 1280, ph = low ? 540 : 720;
        final Tex t = new Tex();
        int[] id = new int[1];
        GLES20.glGenTextures(1, id, 0);
        t.id = id[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, t.id);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        t.st = new SurfaceTexture(t.id);
        t.st.setDefaultBufferSize(pw, ph);
        android.opengl.Matrix.setIdentityM(t.matrix, 0);
        t.st.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() {
            @Override public void onFrameAvailable(SurfaceTexture s) { t.fresh = true; }
        });
        t.surface = new Surface(t.st);
        screens.put(w.type, t);
        apps.open(w.type, t.surface, pw, ph);
    }

    private void dropObject() { placing = null; saveObjects(); dirty = true; }

    private void useWorld() {
        if (!"blocks".equals(menus.world())) return;
        BlockWorld w = menus.blocks();
        // Rayo desde los ojos: 1,6 m = 3,2 bloques sobre los pies.
        if (w.use(w.x, w.feet() + 3.2f, w.z, px, py, pz)) {
            menus.session().blockChanged(w.last);
            if (settings.feedback && feedback != null) feedback.play();
            dirty = true;
        }
    }

    private float botTimer;

    /** Movimiento y reglas de los juegos. */
    private void tickGames(float dt) {
        if (menus.inPanelGame() && menus.arcade().update(dt)) dirty = true;
        String w = menus.world();
        Session net = menus.session();
        if (net.update(dt, w == null ? "" : w)) dirty = true;
        menus.tag().remote = net.guest();
        if (w == null) return;
        if (w.equals("tag")) {
            if (net.guest()) menus.tag().rivals.clear();
            else menus.tag().fillRivals(net.players.size());
        } else if (!net.online() && (botTimer += dt) > 1.5f) { // a solas, un bot construye contigo
            botTimer = 0;
            if (menus.blocks().botBuild()) dirty = true;
        }
        float fx = -head[2], fz = -head[8], len = (float) Math.hypot(fx, fz);
        float forward = walkStick != 0 ? walkStick : menus.walking() ? 1 : 0;
        if (len > .2f && forward != 0) {
            float step = forward * dt * (w.equals("tag") ? 2.6f : 3f) / len;
            if (w.equals("tag")) menus.tag().move(fx * step, fz * step);
            else menus.blocks().move(fx * step, fz * step); // en bloques/s
        }
        // Como anfitrion la partida sigue aunque salgas al menu.
        if (w.equals("tag") && menus.tag().update(dt)) {
            dirty = true;
            if (!menus.tag().playing()) menus.saveGames();
        }
        // Los botones siguen a la vista si te das la vuelta.
        float yaw = HeadMath.yawOf(head);
        if (Math.cos(yaw - hudYaw) < Math.cos(Math.toRadians(55))) { hudYaw = yaw; dirty = true; }
    }

    private String lastWorld;

    private void drop() {
        settings.saveWindow(moving);
        moving = null;
        dirty = true;
    }

    private void activate(Panel p) {
        dirty = true;
        if (settings.feedback && feedback != null) feedback.play();
        VWindow w = p.window;
        String id = p.id;
        if (w != null) {
            active = w;
            String cmd = id.substring(2);
            if (cmd.equals("screen")) apps.click(w.type, p.hitX, p.hitY);
            else if (cmd.equals("close")) close(w);
            else if (cmd.equals("min")) { w.minimized = !w.minimized; if (keyboardFor == w) keyboardFor = null; }
            else if (cmd.equals("move")) { moving = w; stillTime = 0; keyboardFor = null; }
            else if (cmd.equals("smaller")) { w.resize(1 / 1.15f); settings.saveWindow(w); }
            else if (cmd.equals("bigger")) { w.resize(1.15f); settings.saveWindow(w); }
            else if (cmd.equals("near")) { w.push(-.3f); settings.saveWindow(w); }
            else if (cmd.equals("far")) { w.push(.3f); settings.saveWindow(w); }
            else if (cmd.equals("cinema")) { w.cinema = !w.cinema; keyboardFor = null; }
            else if (cmd.equals("pointer")) w.pointer = !w.pointer;
            else if (cmd.equals("keyboard")) keyboardFor = keyboardFor == w ? null : w;
            else if (cmd.equals("up")) apps.scroll(w.type, -1);
            else if (cmd.equals("down")) apps.scroll(w.type, 1);
            else if (cmd.equals("m1")) timer.add(-60000, now());
            else if (cmd.equals("p1")) timer.add(60000, now());
            else if (cmd.equals("p5")) timer.add(300000, now());
            else if (cmd.equals("tstart")) timer.toggle(now());
            else if (cmd.equals("treset")) timer.reset();
            else if (cmd.equals("sw")) timer.toggleStopwatch(now());
            else if (cmd.equals("swreset")) timer.resetStopwatch();
            else if (!cmd.equals("activate") && !cmd.equals("clock")) apps.command(w.type, cmd);
        } else if (id.startsWith("obj.")) {
            int i = Integer.parseInt(id.substring(4));
            if (i < objects.size()) { selected = objects.get(i); menuVisible = true; menus.activate("camera"); }
        } else if (searching && (id.startsWith("k.") || id.startsWith("kb."))) {
            typeSearch(p);
        } else if (id.startsWith("k.")) {
            if (keyboardFor != null) apps.type(keyboardFor.type, p.title);
        } else if (id.startsWith("kb.")) {
            String k = id.substring(3);
            if (k.equals("shift")) keyboard.shift = !keyboard.shift;
            else if (k.equals("sym")) keyboard.symbols = !keyboard.symbols;
            else if (k.equals("hide")) keyboardFor = null;
            else if (keyboardFor != null) {
                if (k.equals("space")) apps.type(keyboardFor.type, " ");
                else if (k.equals("del")) apps.key(keyboardFor.type, KeyEvent.KEYCODE_DEL);
                else if (k.equals("enter")) apps.key(keyboardFor.type, KeyEvent.KEYCODE_ENTER);
                else apps.dictate(keyboardFor.type);
            }
        } else if (id.equals("menu")) {
            menuVisible = !menuVisible;
            menuYaw = 0;
            menus.home();
            age = 0;
        } else if (id.equals("alarm")) alarm = false;
        else {
            menus.activate(id);
            if (!id.equals("recenter") && !id.equals("mode")) age = .12f;
        }
    }

    private void typeSearch(Panel p) {
        String id = p.id;
        if (id.startsWith("k.")) searchText += p.title;
        else if (id.equals("kb.space")) searchText += " ";
        else if (id.equals("kb.del")) searchText = searchText.length() > 0 ? searchText.substring(0, searchText.length() - 1) : "";
        else if (id.equals("kb.shift")) keyboard.shift = !keyboard.shift;
        else if (id.equals("kb.sym")) keyboard.symbols = !keyboard.symbols;
        else searching = false; // Enter u Ocultar
        menus.setQuery(searchText);
    }

    private static long now() { return SystemClock.elapsedRealtime(); }

    private Panel pick(float x, float y, float z) {
        Panel best = null;
        float bt = Float.MAX_VALUE, hx = 0, hy = 0;
        for (Panel p : panels) {
            float t = p.hit(x, y, z);
            if (t > 0 && t < bt) { bt = t; best = p; hx = p.hitX; hy = p.hitY; }
        }
        if (best != null) { best.hitX = hx; best.hitY = hy; }
        return best;
    }

    // --- GL ---
    @Override public void onSurfaceCreated(GL10 gl, EGLConfig c) {
        colorProg = Gl.program(Shaders.COLOR_V, Shaders.COLOR_F);
        texProg = Gl.program(Shaders.TEX_V, Shaders.TEX_F);
        lensProg = Gl.program(Shaders.LENS_V, Shaders.LENS_F);
        extProg = Gl.program(Shaders.EXT_V, Shaders.EXT_F);
        models = new Models();
        world.invalidate();
        tPos = GLES20.glGetAttribLocation(texProg, "aPos"); tUv = GLES20.glGetAttribLocation(texProg, "aUv");
        tMvp = GLES20.glGetUniformLocation(texProg, "uMvp"); tGlow = GLES20.glGetUniformLocation(texProg, "uGlow");
        cPos = GLES20.glGetAttribLocation(colorProg, "aPos"); cColor = GLES20.glGetAttribLocation(colorProg, "aColor");
        cMvp = GLES20.glGetUniformLocation(colorProg, "uMvp");
        eMvp = GLES20.glGetUniformLocation(extProg, "uMvp"); eTex = GLES20.glGetUniformLocation(extProg, "uTex");
        lCenter = GLES20.glGetUniformLocation(lensProg, "uCenter"); lAspect = GLES20.glGetUniformLocation(lensProg, "uAspect");
        lScale = GLES20.glGetUniformLocation(lensProg, "uScale"); lTan = GLES20.glGetUniformLocation(lensProg, "uTan");
        lK = GLES20.glGetUniformLocation(lensProg, "uK");
        if (camera.running()) { camera.textureId = 0; camera.stop(); cameraWait = .2f; } // contexto nuevo
        cache.clear();
        for (VWindow w : windows)
            if (w.hasScreen()) {
                Tex old = screens.remove(w.type);
                createScreen(w); // reconecta la pantalla virtual existente
                if (old != null) { old.surface.release(); old.st.release(); }
            }
        // El contexto se ha recreado: los identificadores antiguos ya no valen.
        textures.clear();
        fboW = fboH = 0;
        fbo[0] = fboTex[0] = fboDepth[0] = 0;
        dirty = true;
        builtTheme = -1;
        last = 0;
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { width = w; height = h; }

    private List<Panel> layout() {
        List<Panel> l = new ArrayList<Panel>();
        VWindow c = cinema();
        String t = Countdown.format(timer.left(now()));
        String sw = Countdown.format(timer.stopwatch(now()) / 1000 * 1000);
        if (menus.world() != null) {
            for (Panel p : menus.build()) { p.azimuth += hudYaw; l.add(p); }
            return l;
        }
        for (VWindow w : windows)
            if (!menus.inGame() && (c == null || c == w))
                l.addAll(w.panels(w == active, t, sw, timer.running(), timer.stopwatchRunning()));
        if (alarm) {
            Panel p = new Panel("alarm", "TIEMPO TERMINADO", "timer", 0, .5f, 1.5f, .8f, .5f);
            p.azimuth = HeadMath.yawOf(head);
            p.subtitle = "Pulsa para parar";
            l.add(p);
        }
        if (c != null) return l;
        if (searching) {
            Panel field = new Panel("title", searchText.length() > 0 ? searchText : "Escribe el nombre", "", 0, -.2f, 1.6f, 1.2f, .25f);
            field.clickable = false;
            field.azimuth = menuYaw;
            l.add(field);
            l.addAll(keyboard.build(menuYaw));
            return l;
        }
        if (!menus.inGame())
            for (int i = 0; i < objects.size(); i++) {
                SceneObject o = objects.get(i);
                Panel tag = new Panel("obj." + i, (o == selected ? "\u25cf " : "") + SceneObject.NAMES[o.type], "", 0,
                        o.y - .14f, o.distance, .38f, .13f);
                tag.azimuth = o.azimuth;
                l.add(tag);
            }
        if (keyboardFor != null) {
            l.addAll(keyboard.build(keyboardFor.azimuth));
            return l;
        }
        if (menuVisible) {
            for (Panel p : menus.build()) {
                if (!windows.isEmpty()) { // por delante de las ventanas, mismo tamano aparente
                    p.distance *= .7f; p.y *= .7f; p.width *= .7f; p.height *= .7f;
                }
                float k = 1 + settings.menuSize * .12f;
                p.width *= k; p.height *= k; p.y *= k;
                p.azimuth *= k;
                p.azimuth += menuYaw;
                l.add(p);
            }
            if (menus.atHome()) {
                Panel clock = new Panel("hud", new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()),
                        "", -50, .5f, 2.5f, .7f, .42f);
                clock.subtitle = new SimpleDateFormat("EEE d MMM", new Locale("es")).format(new Date())
                        + (timer.running() ? "  |  " + t : "");
                clock.clickable = false;
                clock.azimuth = clock.azimuth * (1 + settings.menuSize * .12f) + menuYaw;
                l.add(clock);
            }
        }
        float y = -1.28f;
        if (menus.inPanelGame()) y = -1.45f;
        if (menus.inLibrary()) y = -1.34f;
        List<Panel> bar = new ArrayList<Panel>();
        if (!menus.atHome() && menuVisible) bar.add(Menus.bar("back", "Volver", "back", -25, y));
        if (!windows.isEmpty()) bar.add(Menus.bar("menu", menuVisible ? "Ocultar menu" : "Menu", "grid", -8.5f, y));
        bar.add(Menus.bar("recenter", "Recentrar", "target", 8.5f, y));
        bar.add(Menus.bar("mode", settings.vr ? "Salir de VR" : "Entrar en VR", "glasses", 25, y));
        // Con ventanas abiertas la barra queda mas baja para no taparlas.
        if (!windows.isEmpty()) for (Panel p : bar) p.y = -1.6f;
        for (Panel p : bar) {
            float k = 1 + settings.menuSize * .12f;
            p.width *= k; p.height *= k; p.y *= k;
            p.azimuth = p.azimuth * k + menuYaw;
        }
        l.addAll(bar);
        return l;
    }

    private void rebuild() {
        if (builtTheme != settings.theme || builtQuality != quality() || builtEnv != settings.env) {
            builtTheme = settings.theme; builtQuality = quality(); builtEnv = settings.env;
            room.build(builtTheme, builtQuality, builtEnv);
        }
        textures.clear();
        panels = layout();
        Map<String, int[]> used = new HashMap<String, int[]>();
        for (Panel p : panels) {
            String key = p.id + '|' + p.title + '|' + p.subtitle + '|' + p.width + 'x' + p.height + '|' + settings.theme + settings.contrast;
            int[] t = used.get(key);
            if (t == null) t = cache.remove(key);
            if (t == null) {
                Bitmap b = PanelPainter.paint(p, Room.accent(settings.theme), settings.contrast);
                t = new int[1];
                GLES20.glGenTextures(1, t, 0);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
                params();
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
                b.recycle();
            }
            used.put(key, t);
            textures.add(t);
        }
        order = new int[panels.size()];
        for (int i = 0; i < order.length; i++) { // insercion: de lejos a cerca
            int j = i;
            while (j > 0 && panels.get(order[j - 1]).distance < panels.get(i).distance) { order[j] = order[j - 1]; j--; }
            order[j] = i;
        }
        for (int[] t : cache.values()) GLES20.glDeleteTextures(1, t, 0);
        cache.clear();
        cache.putAll(used);
        dirty = false;
    }

    private void beep() {
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_ALARM, 90);
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600);
        } catch (RuntimeException e) {
            tone = null; // sin audio disponible: queda el aviso visual
        }
    }

    /** Temporizador, reloj, ventana en movimiento y cuadros nuevos de las pantallas. */
    private void tick(float dt) {
        time += dt;
        age += dt;
        long n = now();
        if (timer.finished(n)) { alarm = true; alarmUntil = n + 30000; nextBeep = n; dirty = true; }
        if (alarm && n >= nextBeep) {
            if (n > alarmUntil) { alarm = false; dirty = true; }
            else { beep(); nextBeep = n + 1200; }
        }
        if (n / 1000 != lastSecond) { lastSecond = n / 1000; dirty = true; }
        if (moving != null) {
            float x = px, y = py, z = pz;
            moving.azimuth = (float) Math.atan2(x, -z);
            moving.y = Math.max(-.6f, Math.min(1.4f, moving.distance * y / (float) Math.max(.3, Math.hypot(x, z))));
            // Sin mando: se suelta al mantener la cabeza quieta.
            if (x * sx + y * sy + z * sz < Math.cos(Math.toRadians(2.5))) { sx = x; sy = y; sz = z; stillTime = 0; }
            else stillTime += dt;
            if (stillTime > settings.dwell + .5f) { gaze.lock(x, y, z); drop(); }
            dirty = true;
        }
        if (settings.seeThrough && !arWanted && !cameraFailed) { // fondo real por seguridad
            arWanted = true;
            cameraWait = settings.hands ? .6f : 0;
        }
        if (arWanted && !camera.running()) {
            cameraWait -= dt;
            if (cameraWait <= 0) startCamera();
        }
        camera.update();
        if (placing != null) {
            placing.aim(px, py, pz);
            if (px * sx + py * sy + pz * sz < Math.cos(Math.toRadians(2.5))) { sx = px; sy = py; sz = pz; stillTime = 0; }
            else stillTime += dt;
            if (stillTime > settings.dwell + .5f) { gaze.lock(px, py, pz); dropObject(); }
            dirty = true;
        }
        if (menus.game().update(n)) {
            settings.bestScore = menus.game().best;
            settings.save();
            dirty = true;
        }
        if (catalog != null && catalog.version != appsVersion) { appsVersion = catalog.version; dirty = true; }
        for (Tex t : screens.values())
            if (t.fresh) {
                t.fresh = false;
                t.st.updateTexImage();
                t.st.getTransformMatrix(t.matrix);
            }
    }

    private static void params() {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
    }

    private void updateHead() {
        if (tracker.get(dev)) {
            HeadMath.cameraToScene(dev, displayRotation, raw);
            if (needRecenter) { yawOffset = HeadMath.yawOf(raw); needRecenter = false; }
            // En modo tactil el arrastre se suma a la orientacion del sensor.
            HeadMath.recenter(raw, yawOffset - turn - (settings.vr ? 0 : manualYaw), head);
        } else {
            HeadMath.fromYawPitch(manualYaw + turn, manualPitch, head);
        }
    }

    private float handFov() {
        // Con la imagen ampliada, la mano dibujada tiene que ampliarse igual.
        return camera.running() ? (float) Math.toDegrees(2 * Math.atan(
                Math.tan(Math.toRadians(camera.hfov / 2)) * cameraZoom())) : 65;
    }

    /** Ampliacion para que la camara cubra casi toda la vista de cada ojo (1 = tamano real). */
    private float cameraZoom() {
        if (!settings.fillView || width == 0 || height == 0) return 1;
        float tanH = (float) Math.tan(Math.toRadians(camera.hfov / 2)), tanV = tanH / camera.aspect;
        float eyeAspect = (settings.vr ? width / 2f : width) / height;
        float visible = settings.vr ? .9f : .7f; // media altura visible (70 grados sin gafas)
        return Math.max(1, Math.max(visible * eyeAspect / tanH, visible / tanV));
    }
    private float handGain() { return camera.running() ? 1f : new float[]{1f, 1.35f, 1.8f}[settings.reach]; }

    private boolean handVisible() { return handAspect > 0; }

    /** Actualiza el puntero y aplica pinza / puno. */
    private void updateHands(float dt) {
        handAspect = settings.hands && hands != null ? hands.get(handPts) : 0;
        px = -head[2]; py = -head[5]; pz = -head[8];
        if (!handVisible()) {
            // Margen breve: un fotograma perdido no debe volver a activar la mirada.
            handGrace -= dt;
            if (handGrace <= 0) { gestures.lost(); pinchOn = null; }
            return;
        }
        handGrace = .6f;
        hands.setPrecise(settings.precise && quality() > 0);
        long sample = hands.sample;
        int g = gestures.update(handPts, handAspect, dt, sample != handSample);
        handSample = sample;
        HandGestures.ray(gestures.x, gestures.y, handAspect, handFov(), handGain(), handRay);
        px = head[0] * handRay[0] + head[1] * handRay[1] + head[2] * handRay[2];
        py = head[3] * handRay[0] + head[4] * handRay[1] + head[5] * handRay[2];
        pz = head[6] * handRay[0] + head[7] * handRay[1] + head[8] * handRay[2];
        focus = null;
        gestures.threshold = new float[]{.26f, .34f, .44f}[settings.pinch];
        float rawY = handPts[16];
        applyMagnet();
        if (g == HandGestures.PINCH) {
            Panel p = pick(px, py, pz);
            if (settings.pinchScroll && p != null && p.content && moving == null && placing == null) {
                pinchOn = p; // se decide al soltar: clic o desplazamiento
                pinchY = rawY;
                pinchHitX = p.hitX;
                pinchHitY = p.hitY;
            } else {
                select();
                rebuild();
            }
        } else if (g == HandGestures.FIST) {
            pinchOn = null;
            toggleMenu();
            rebuild();
        }
        if (pinchOn != null && !gestures.pinching()) {
            float dy = rawY - pinchY;
            if (Math.abs(dy) > .08f) apps.scroll(pinchOn.window.type, dy < 0 ? 1 : -1);
            else apps.click(pinchOn.window.type, pinchHitX, pinchHitY); // donde empezo la pinza
            pinchOn = null;
        }
    }

    private void applyMagnet() {
        magnet = false;
        if (moving != null || placing != null || menus.world() != null || pick(px, py, pz) != null) return;
        float yaw = (float) Math.atan2(px, -pz), pitch = (float) Math.asin(Math.max(-1, Math.min(1, py)));
        Panel p = Focus.nearest(panels, yaw, pitch, 3.5f);
        if (p == null) return;
        float a = Focus.yaw(p), b = Focus.pitch(p);
        px = magnetX = (float) (Math.sin(a) * Math.cos(b));
        py = magnetY = (float) Math.sin(b);
        pz = magnetZ = (float) (-Math.cos(a) * Math.cos(b));
        magnet = true;
    }

    /** Puno cerrado: abre el menu delante de ti (o lo oculta si hay ventanas). */
    private void toggleMenu() {
        if (moving != null) drop();
        keyboardFor = null;
        searching = false;
        if (cinema() != null) cinema().cinema = false;
        menuVisible = !menuVisible || windows.isEmpty();
        menus.home();
        if (menuVisible) menuYaw = HeadMath.yawOf(head);
        age = 0;
        dirty = true;
    }

    private static boolean rescue(Panel p) {
        return p != null && (p.id.equals("menu") || p.id.equals("back") || p.id.equals("settings")
                || p.id.equals("controls") || p.id.equals("gazeSelect"));
    }

    private static boolean same(Panel a, Panel b) { return a.id.equals(b.id) && a.window == b.window; }

    @Override public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        int target = settings.saver ? 30 : 60;
        if (settings.saver) { // limita a 30 fps
            long spare = 33 - (now - frameStart) / 1000000;
            if (spare > 0 && spare < 34) SystemClock.sleep(spare);
        }
        frameStart = System.nanoTime();
        if (perf.frame(dt, target) && settings.autoQuality) dirty = true;
        turn += turnRate * dt * 1.6f;
        if (scrollRate != 0 && active != null && active.hasScreen() && (scrollWait -= dt) <= 0) {
            apps.scroll(active.type, scrollRate > 0 ? 1 : -1);
            scrollWait = .45f;
        }
        if (hands != null) hands.setDelay(settings.saver || quality() == 0 ? 80 : 15);
        updateHead();
        updateHands(dt);
        tick(dt);
        if (lastWorld != null && menus.world() == null) menus.saveGames();
        lastWorld = menus.world();
        tickGames(dt);
        if (dirty) rebuild();

        boolean handMode = handVisible() || handGrace > 0;
        if (!handMode) applyFocus();
        pointed = moving == null && placing == null ? pick(px, py, pz) : null;
        boolean aimWorld = pointed == null && menus.world() != null && "blocks".equals(menus.world());
        if (settings.vr && !handMode && settings.gazeSelect && focus == null && aimWorld) {
            if (gaze.update(worldTarget, px, py, pz, dt, Math.max(1.2f, settings.dwell)) != null) {
                useWorld();
                rebuild();
            }
        } else if (settings.vr && !handMode && settings.gazeSelect && focus == null) {
            // Los paneles se recrean cada segundo: conservar el mismo objetivo.
            Panel old = gaze.target();
            if (pointed != null && old != null && pointed != old && same(pointed, old)) gaze.retarget(pointed);
            Panel done = gaze.update(pointed, px, py, pz, dt,
                    menus.inGame() ? Math.min(.5f, settings.dwell) : settings.dwell);
            if (done != null) { activate(done); rebuild(); }
        } else if (!handMode && focus == null && settings.vr && rescue(pointed)) {
            // Con la mirada desactivada, el camino para reactivarla sigue funcionando (lento).
            Panel old = gaze.target();
            if (old != null && pointed != old && same(pointed, old)) gaze.retarget(pointed);
            Panel done = gaze.update(pointed, px, py, pz, dt, 3.5f);
            if (done != null) { activate(done); rebuild(); }
        } else if (handMode || !settings.gazeSelect || focus != null) {
            gaze.update(null, px, py, pz, dt, settings.dwell); // con manos solo cuenta la pinza
        }

        // Vista = transpuesta de camara->escena.
        Matrix.setIdentityM(view, 0);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++) view[c * 4 + r] = head[c * 3 + r];

        int bg = camera.running() ? 0 : menus.world() != null ? "blocks".equals(menus.world()) ? 0x6cb8f0 : 0x070b1c
                : cinema() != null ? 0 : Room.background(settings.theme);
        float br = ((bg >> 16) & 255) / 255f, bgc = ((bg >> 8) & 255) / 255f, bb = (bg & 255) / 255f;
        if (!settings.vr) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
            GLES20.glViewport(0, 0, width, height);
            GLES20.glClearColor(br, bgc, bb, 1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            float th = (float) Math.tan(Math.toRadians(35)) * NEAR, a = width / (float) height;
            Matrix.frustumM(proj, 0, -th * a, th * a, -th, th, NEAR, FAR);
            scene(0, false);
            return;
        }

        int eyeW = width / 2, eyeH = height;
        float scale = QUALITY_SCALE[quality()];
        int w = Math.max(1, Math.round(eyeW * scale)), h = Math.max(1, Math.round(eyeH * scale));
        if (w != fboW || h != fboH) makeFbo(w, h);
        // Distancia entre centros de lente en pixeles.
        float lensPx = settings.lensMm / 25.4f * xdpi;
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? -1 : 1;
            float centerX = Math.max(-0.5f, Math.min(0.5f, (width / 2f + side * lensPx / 2 - (i * eyeW + eyeW / 2f)) / (eyeW / 2f)));
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0]);
            GLES20.glViewport(0, 0, w, h);
            GLES20.glClearColor(br, bgc, bb, 1);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
            float tan = 1.0f, a = eyeW / (float) eyeH;
            Matrix.frustumM(proj, 0, -tan * a * NEAR, tan * a * NEAR, -tan * NEAR, tan * NEAR, NEAR, FAR);
            scene(side * settings.ipd / 2, true);
            lensPass(i * eyeW, eyeW, eyeH, centerX, a, tan);
        }
    }

    private void makeFbo(int w, int h) {
        if (fbo[0] != 0) {
            GLES20.glDeleteFramebuffers(1, fbo, 0);
            GLES20.glDeleteTextures(1, fboTex, 0);
            GLES20.glDeleteRenderbuffers(1, fboDepth, 0);
        }
        GLES20.glGenFramebuffers(1, fbo, 0);
        GLES20.glGenTextures(1, fboTex, 0);
        GLES20.glGenRenderbuffers(1, fboDepth, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[0]);
        params();
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGB, w, h, 0, GLES20.GL_RGB, GLES20.GL_UNSIGNED_BYTE, null);
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, fboDepth[0]);
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, w, h);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0]);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex[0], 0);
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, fboDepth[0]);
        fboW = w; fboH = h;
    }

    private void lensPass(int x, int w, int h, float centerX, float aspect, float tan) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glViewport(x, 0, w, h);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_BLEND);
        GLES20.glUseProgram(lensProg);
        int a = 0;
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[0]);
        GLES20.glUniform2f(lCenter, centerX, 0);
        GLES20.glUniform1f(lAspect, aspect);
        // vP va de -1 a 1: uScale es la tangente a media altura de pantalla.
        GLES20.glUniform1f(lScale, settings.distortion ? 0.75f : tan);
        GLES20.glUniform1f(lTan, tan);
        GLES20.glUniform1f(lK, settings.distortion ? 1 : 0);
        GLES20.glEnableVertexAttribArray(a);
        GLES20.glVertexAttribPointer(a, 2, GLES20.GL_FLOAT, false, 0, fullQuad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(a);
    }

    private void scene(float eyeX, boolean reticle) {
        System.arraycopy(view, 0, eye, 0, 16);
        eye[12] = -eyeX; // view ya es rotacion pura; desplazamiento en espacio de camara
        Matrix.multiplyMM(mvp, 0, proj, 0, eye, 0);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_BLEND);
        if (camera.running()) passthroughQuad();
        drawColor(mvp, true);
        if (menus.world() != null) {
            // Con camara, el juego se pinta dos veces: primero solo profundidad y luego
            // semitransparente, para seguir viendo los obstaculos reales.
            boolean ghost = camera.running();
            for (int pass = ghost ? 0 : 1; pass < 2; pass++) {
            if (ghost && pass == 0) GLES20.glColorMask(false, false, false, false);
            if (ghost && pass == 1) {
                GLES20.glColorMask(true, true, true, true);
                GLES20.glDepthFunc(GLES20.GL_LEQUAL);
                GLES20.glEnable(GLES20.GL_BLEND);
                GLES20.glBlendColor(0, 0, 0, .45f);
                GLES20.glBlendFunc(GLES20.GL_CONSTANT_ALPHA, GLES20.GL_ONE_MINUS_CONSTANT_ALPHA);
            }
            if (menus.world().equals("blocks")) world.blocks(menus.blocks(), mvp, cMvp);
            else world.arena(menus.tag(), models, time, mvp, cMvp);
            world.people(menus.world(), menus.session(), menus.blocks(), menus.tag(), models, mvp, cMvp);
            }
            GLES20.glDepthFunc(GLES20.GL_LESS);
            GLES20.glDisable(GLES20.GL_BLEND);
        }
        if (menus.world() == null && cinema() == null && !camera.running() && !settings.calm && quality() > 0) animated();
        if (cinema() == null && !menus.inGame()) drawObjects();

        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glUseProgram(texProg);
        int aPos = tPos, aUv = tUv, uMvp = tMvp, uGlow = tGlow;
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aUv);
        unitQuad.position(0);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 20, unitQuad);
        unitQuad.position(3);
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 20, unitQuad);
        float appear = settings.calm ? 1 : Math.min(1, age / .35f);
        appear = 1 - (1 - appear) * (1 - appear);
        for (int i : order) {
            Panel p = panels.get(i);
            boolean hover = (settings.vr || handVisible()) && p.clickable
                    && pointed != null && same(p, pointed);
            float d = p.distance - (hover && !settings.calm ? 0.1f : 0);
            boolean isScreen = p.content;
            if (isScreen) { hover = false; d = p.distance; }
            float s = d / p.distance * (hover ? 1.08f : 1);
            if (p.window == null) s *= .85f + .15f * appear;
            Matrix.setIdentityM(model, 0);
            Matrix.translateM(model, 0, (float) Math.sin(p.azimuth) * d, p.y * d / p.distance, -(float) Math.cos(p.azimuth) * d);
            Matrix.rotateM(model, 0, -(float) Math.toDegrees(p.azimuth), 0, 1, 0);
            Matrix.translateM(model, 0, p.u * d / p.distance, 0, 0);
            Matrix.scaleM(model, 0, p.width * s, p.height * s, 1);
            Matrix.multiplyMM(m2, 0, mvp, 0, model, 0);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, m2, 0);
            GLES20.glUniform1f(uGlow, hover ? settings.contrast ? .35f : .12f : 0);
            Tex screen = isScreen ? screens.get(p.window.type) : null;
            if (screen != null) {
                drawScreen(screen, m2);
                GLES20.glUseProgram(texProg);
            } else {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.get(i)[0]);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            }
        }
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aUv);
        if (handVisible()) drawHand(eyeX);
        if (reticle) reticle(eyeX);
    }

    private void drawScreen(Tex t, float[] m) { external(t.id, t.matrix, m); }

    private void external(int texture, float[] texMatrix, float[] m) {
        GLES20.glUseProgram(extProg);
        GLES20.glUniformMatrix4fv(eMvp, 1, false, m, 0);
        GLES20.glUniformMatrix4fv(eTex, 1, false, texMatrix, 0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glEnableVertexAttribArray(1);
        unitQuad.position(0);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 20, unitQuad);
        unitQuad.position(3);
        GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 20, unitQuad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    /** Imagen de la camara al angulo real, igual en los dos ojos (sin profundidad). */
    private void passthroughQuad() {
        float d = 20, w = 2 * d * (float) Math.tan(Math.toRadians(camera.hfov / 2)) * cameraZoom(), h = w / camera.aspect;
        float[] m = new float[16];
        Matrix.translateM(m, 0, proj, 0, 0, 0, -d);
        Matrix.scaleM(m, 0, camera.flipped ? -w : w, camera.flipped ? -h : h, 1);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        external(camera.textureId, camera.matrix, m);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }

    private void drawObjects() {
        GLES20.glUseProgram(colorProg);
        int uMvp = cMvp;
        float[] m = tmp;
        for (SceneObject o : objects) {
            Matrix.translateM(m, 0, mvp, 0, (float) Math.sin(o.azimuth) * o.distance, o.y,
                    -(float) Math.cos(o.azimuth) * o.distance);
            float bob = o.type == 0 ? (float) Math.sin(time * 2) * .02f : 0;
            Matrix.translateM(m, 0, 0, bob, 0);
            Matrix.rotateM(m, 0, -(float) Math.toDegrees(o.azimuth) + o.turn, 0, 1, 0);
            Matrix.scaleM(m, 0, o.scale, o.scale, o.scale);
            GLES20.glUniformMatrix4fv(uMvp, 1, false, m, 0);
            models.draw(o.type, 0, 1);
        }
    }

    /** Globo que gira sobre una peana y particulas flotando. */
    private void animated() {
        float[] m = tmp;
        int uMvp = cMvp, aPos = cPos, aColor = cColor;
        Matrix.translateM(m, 0, mvp, 0, 2.6f, -.55f + .05f * (float) Math.sin(time), -2.9f);
        Matrix.rotateM(m, 0, time * 20 % 360, 0, 1, 0);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, m, 0);
        room.drawHologram(aPos, aColor);
        Matrix.rotateM(m, 0, mvp, 0, time * 2 % 360, 0, 1, 0);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, m, 0);
        room.drawParticles(aPos, aColor);
    }

    private void drawColor(float[] m, boolean drawRoom) {
        GLES20.glUseProgram(colorProg);
        int aPos = cPos, aColor = cColor;
        GLES20.glUniformMatrix4fv(cMvp, 1, false, m, 0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aColor);
        if (drawRoom) { if (menus.world() == null && cinema() == null && !camera.running()) room.draw(aPos, aColor); }
        else {
            ringBuf.position(0);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 28, ringBuf);
            ringBuf.position(3);
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, 28, ringBuf);
        }
    }

    /** Punto central y anillo de progreso, en espacio de camara. */
    private void reticle(float eyeX) {
        float progress = gaze.progress(settings.dwell);
        float z = -1.8f;
        int filled = Math.round(progress * 48);
        Matrix.translateM(mvp, 0, proj, 0, -eyeX, 0, 0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        drawColor(mvp, false);
        if (handVisible()) {
            // El cursor va donde apunta la mano (pasado a espacio de camara).
            float cx = handRay[0], cy = handRay[1], cz = handRay[2];
            if (magnet) { // pasar la direccion del boton a espacio de camara
                cx = head[0] * magnetX + head[3] * magnetY + head[6] * magnetZ;
                cy = head[1] * magnetX + head[4] * magnetY + head[7] * magnetZ;
                cz = head[2] * magnetX + head[5] * magnetY + head[8] * magnetZ;
            }
            float t = -z / -cz;
            boolean on = gestures.pinching();
            ringAt(cx * t, cy * t, on ? 0 : .022f, .034f, z, 48, on ? .3f : 1, 1, on ? .8f : 1);
            return;
        }
        ring(0, 0.008f, z, 48, 1, 1, 1);
        if (filled > 0) ring(0.026f, 0.040f, z, filled, 0.3f, 1f, 0.8f);
    }

    private static final int[] BONES = {0,1,1,2,2,3,3,4,0,5,5,6,6,7,7,8,5,9,9,10,10,11,11,12,
            9,13,13,14,14,15,15,16,13,17,17,18,18,19,19,20,0,17};

    /** Esqueleto de la mano como referencia visual (lineas). */
    private void drawHand(float eyeX) {
        float[] m = new float[16];
        Matrix.translateM(m, 0, proj, 0, -eyeX, 0, 0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        drawColor(m, false);
        int n = 0;
        float[] r = new float[3];
        for (int i : BONES) {
            HandGestures.ray(handPts[3 * i], handPts[3 * i + 1], handAspect, handFov(), handGain(), r);
            float t = 1.8f / -r[2];
            ringData[n++] = r[0] * t; ringData[n++] = r[1] * t; ringData[n++] = -1.8f;
            ringData[n++] = .55f; ringData[n++] = .45f; ringData[n++] = 1; ringData[n++] = 1;
        }
        ringBuf.position(0);
        ringBuf.put(ringData, 0, n);
        ringBuf.position(0);
        GLES20.glLineWidth(4);
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, n / 7);
        GLES20.glLineWidth(1);
    }

    private void ring(float r0, float r1, float z, int segments, float r, float g, float b) {
        ringAt(0, 0, r0, r1, z, segments, r, g, b);
    }

    private void ringAt(float x, float y, float r0, float r1, float z, int segments, float r, float g, float b) {
        if (settings.bigReticle) { r0 *= 2; r1 *= 2; }
        int n = 0;
        for (int i = 0; i <= segments; i++) {
            double a = Math.PI / 2 - i * Math.PI / 24;
            for (int k = 0; k < 2; k++) {
                float rad = k == 0 ? r0 : r1;
                ringData[n++] = x + (float) Math.cos(a) * rad; ringData[n++] = y + (float) Math.sin(a) * rad; ringData[n++] = z;
                ringData[n++] = r; ringData[n++] = g; ringData[n++] = b; ringData[n++] = 1;
            }
        }
        ringBuf.position(0);
        ringBuf.put(ringData, 0, n);
        ringBuf.position(0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, n / 7);
    }
}

package com.mobilequest;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.opengl.GLSurfaceView;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.mobilequest.core.HeadTracker;
import com.mobilequest.core.Settings;
import com.mobilequest.render.VrRenderer;
import com.mobilequest.ui.Menus;
import com.mobilequest.ui.AppHost;
import com.mobilequest.ui.AppCatalog;
import com.mobilequest.core.SceneObject;
import com.mobilequest.ui.HandTracker;
import com.mobilequest.ui.CrashLog;

public final class MainActivity extends Activity implements Menus.Host {
    private Settings settings;
    private HeadTracker tracker;
    private Menus menus;
    private AppHost apps;
    private HandTracker hands;
    private AppCatalog catalog;
    private VrRenderer renderer;
    private GLSurfaceView gl;
    private float downX, downY, lastX, lastY;
    private boolean dragged;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        CrashLog.install(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new Settings(this);
        tracker = new HeadTracker(this);
        catalog = new AppCatalog(this);
        menus = new Menus(settings, this);
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        float xdpi = dm.xdpi > 100 && dm.xdpi < 700 ? dm.xdpi : dm.densityDpi;
        apps = new AppHost(this);
        renderer = new VrRenderer(settings, tracker, menus, xdpi, apps);
        hands = new HandTracker(this);
        renderer.setHandTracker(hands);
        renderer.setCatalog(catalog);
        gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
        gl.setPreserveEGLContextOnPause(true);
        gl.setRenderer(renderer);

        FrameLayout root = new FrameLayout(this);
        root.addView(gl);
        final TextView splash = new TextView(this);
        splash.setText("MOBILE QUEST\n\nGira el movil en horizontal y colocalo en las gafas");
        splash.setTextSize(22);
        splash.setGravity(Gravity.CENTER);
        splash.setTextColor(0xFF7CC4FF);
        splash.setBackgroundColor(0xFF050A18);
        root.addView(splash);
        hands.attach(root);
        hands.setEnabled(settings.hands);
        setContentView(root);
        // El fondo es la camara. Si las manos estan activas, ellas ya piden el permiso.
        if (settings.seeThrough && !settings.hands
                && checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 3);
        CrashLog.showIfAny(this);
        setupFeedback();
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
        renderer.maxWindows = mem.totalMem < 3500L << 20 ? 2 : 3;
        splash.postDelayed(new Runnable() {
            @Override public void run() {
                splash.setVisibility(View.GONE);
                gl.queueEvent(new Runnable() { @Override public void run() { renderer.recenter(); } });
            }
        }, 2000);
    }

    private void setupFeedback() {
        final android.media.AudioManager audio = (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
        final android.os.Vibrator vibrator = (android.os.Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        renderer.setFeedback(new VrRenderer.Feedback() {
            @SuppressWarnings("deprecation")
            @Override public void play() {
                audio.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, 1f);
                vibrator.vibrate(20);
            }
        });
    }

    /** Cada 30 s: si la bateria esta muy caliente, baja la calidad. */
    private final Runnable heatCheck = new Runnable() {
        @Override public void run() {
            Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            final int t = b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0); // decimas
            gl.queueEvent(new Runnable() { @Override public void run() { renderer.setHot(t >= 430); } });
            gl.postDelayed(this, 30000);
        }
    };

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level == TRIM_MEMORY_RUNNING_CRITICAL)
            gl.queueEvent(new Runnable() { @Override public void run() { renderer.trimMemory(); } });
    }

    @Override public boolean onGenericMotionEvent(MotionEvent e) {
        if ((e.getSource() & InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK) return super.onGenericMotionEvent(e);
        final float walk = e.getAxisValue(MotionEvent.AXIS_Y);
        final float x = e.getAxisValue(MotionEvent.AXIS_X), y = e.getAxisValue(MotionEvent.AXIS_RZ);
        final int hx = Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_X)), hy = Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_Y));
        // Muchos mandos envian la cruceta como ejes y no como teclas.
        final int code = hx != hatX && hx != 0 ? (hx < 0 ? 21 : 22) : hy != hatY && hy != 0 ? (hy < 0 ? 19 : 20) : 0;
        hatX = hx;
        hatY = hy;
        gl.queueEvent(new Runnable() { @Override public void run() {
            renderer.sticks(x, y, walk);
            if (code != 0) renderer.key(code);
        }});
        return true;
    }
    private int hatX, hatY;

    @Override protected void onResume() {
        super.onResume();
        renderer.displayRotation = getWindowManager().getDefaultDisplay().getRotation();
        tracker.start();
        gl.onResume();
        gl.queueEvent(new Runnable() { @Override public void run() { renderer.retryCamera(); } });
        apps.pause(false);
        hands.resume();
        catalog.reload();
        immersive();
        gl.removeCallbacks(heatCheck);
        gl.post(heatCheck);
    }

    @Override protected void onPause() {
        gl.removeCallbacks(heatCheck);
        gl.queueEvent(new Runnable() { @Override public void run() { renderer.sticks(0, 0, 0); } });
        // En el hilo GL, antes de pausarlo; el motor la reabre al volver.
        gl.queueEvent(new Runnable() { @Override public void run() { renderer.passthrough().stop(); } });
        hands.pause();
        apps.pause(true);
        gl.onPause();
        tracker.stop();
        menus.saveGames();
        super.onPause();
    }

    @Override protected void onDestroy() {
        apps.closeAll();
        renderer.release();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == HandTracker.PERMISSION) hands.permissionResult();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code == AppHost.PICK && result == RESULT_OK && data != null && data.getData() != null)
            apps.picked(data.getData());
    }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) immersive();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        final float x = e.getX(), y = e.getY();
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downX = lastX = x; downY = lastY = y; dragged = false;
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            final float dx = x - lastX, dy = y - lastY;
            lastX = x; lastY = y;
            if (Math.hypot(x - downX, y - downY) > 24) dragged = true;
            if (dragged) gl.queueEvent(new Runnable() { @Override public void run() { renderer.drag(dx, dy); } });
        } else if (e.getAction() == MotionEvent.ACTION_UP && !dragged) {
            gl.queueEvent(new Runnable() { @Override public void run() { renderer.tap(x, y); } });
        }
        return true;
    }

    @Override public boolean onKeyDown(final int code, KeyEvent e) {
        // Volumen abajo, Atras del sistema, etc. siguen funcionando como siempre.
        boolean pad = code == KeyEvent.KEYCODE_VOLUME_UP || (code >= 19 && code <= 23) || code == KeyEvent.KEYCODE_ENTER
                || KeyEvent.isGamepadButton(code) || settings.controls.action(code) >= 0;
        if (renderer.learning() >= 0) pad = code != KeyEvent.KEYCODE_BACK;
        if (!pad) return super.onKeyDown(code, e);
        if (e.getRepeatCount() > 0) return true;
        if (renderer.learning() < 0 && settings.controls.action(code) == com.mobilequest.core.Controls.BACK) {
            onBackPressed();
            return true;
        }
        gl.queueEvent(new Runnable() { @Override public void run() { renderer.key(code); } });
        return true;
    }

    @Override public void onBackPressed() {
        gl.queueEvent(new Runnable() {
            @Override public void run() {
                if (!renderer.back()) runOnUiThread(new Runnable() { @Override public void run() { finish(); } });
            }
        });
    }

    // --- Menus.Host (hilo GL) ---
    @Override public String perfStatus() { return renderer.perfStatus(); }
    @Override public int learning() { return renderer.learning(); }
    @Override public void learn(int action) { renderer.learn(action); }

    @Override public void setHands(boolean on) {
        // Si la camara AR esta abierta, se apaga para que las manos la configuren bien.
        renderer.arEnable(false);
        hands.setEnabled(on);
    }

    @Override public AppCatalog catalog() { return catalog; }
    @Override public void search() { renderer.search(); }
    @Override public SceneObject selectedObject() { return renderer.selectedObject(); }
    @Override public boolean arOn() { return renderer.arOn(); }
    @Override public String arStatus() { return renderer.arStatus(); }

    @Override public void arCommand(final String cmd) {
        if (cmd.equals("toggle") && !renderer.arOn()
                && checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            runOnUiThread(new Runnable() { @Override public void run() {
                android.widget.Toast.makeText(MainActivity.this, "La camara solo se usa para mostrar tu entorno. "
                        + "Acepta el permiso y vuelve a pulsar", android.widget.Toast.LENGTH_LONG).show();
                requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 3);
            }});
            return;
        }
        renderer.arCommand(cmd);
    }

    @Override public void pickFile(String kind) {
        renderer.open("media");
        apps.pickFile(kind);
    }

    @Override public String handStatus() {
        String s = hands.status;
        return s.equals("Activas") ? "Activas " + hands.fps + " fps" : s;
    }

    @Override public void open(String type) { renderer.open(type); }

    @Override public void recenter() { renderer.recenter(); }

    @Override public void toggleMode() { settings.vr = !settings.vr; renderer.recenter(); }

    @Override public String deviceInfo() {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = bat == null ? -1 : bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100
                / Math.max(1, bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        String sensor = tracker.mode == HeadTracker.Mode.GYRO ? "Giroscopio: SI"
                : tracker.mode == HeadTracker.Mode.ACCEL_COMPASS ? "Sin giroscopio: seguimiento impreciso y lento"
                : "Sin sensores: arrastra con el dedo";
        return Build.MANUFACTURER + " " + Build.MODEL + "\nAndroid " + Build.VERSION.RELEASE
                + "\nRAM libre: " + (mi.availMem >> 20) + " de " + (mi.totalMem >> 20) + " MB"
                + "\nBateria: " + pct + " %\n" + sensor;
    }
}

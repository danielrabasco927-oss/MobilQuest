package com.mobilequest.ui;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Camara + MediaPipe Hands en un WebView propio, oculto tras la vista 3D. Solo carga
 * archivos del APK (cualquier otra peticion se bloquea) y la imagen no sale del movil.
 */
public final class HandTracker {
    public static final int PERMISSION = 2;
    private static final String ORIGIN = "https://mq.local/";

    private final Activity activity;
    private FrameLayout root;
    private WebView web;
    private boolean wanted, resumed;
    public volatile String status = "Apagadas";

    private float[] points;
    private float aspect = 4f / 3;
    private long stamp;
    private int frames;
    private long fpsStart;
    public volatile int fps;
    /** Cambia con cada deteccion nueva. */
    public volatile long sample;
    private volatile boolean precise = true;

    public void setPrecise(final boolean on) {
        activity.runOnUiThread(new Runnable() { @Override public void run() {
            if (precise == on) return;
            precise = on;
            if (web != null) { stop(); start(); }
        }});
    }

    /** En modo AR la camara la tiene el motor 3D, que entrega los fotogramas. */
    public interface Frames { String jpeg(); }
    private volatile Frames external;

    public HandTracker(Activity a) { activity = a; }

    /** Pausa entre analisis: mas pausa = menos calor y bateria. */
    private volatile int delay = 15;
    public void setDelay(int ms) { delay = ms; }
    @JavascriptInterface public int delay() { return delay; }

    public void setFrames(final Frames f) {
        activity.runOnUiThread(new Runnable() { @Override public void run() {
            if (external == f) return;
            external = f;
            if (web != null) { stop(); start(); }
        }});
    }

    @JavascriptInterface public String nextFrame() {
        Frames f = external;
        return f == null ? "" : f.jpeg();
    }

    public void attach(FrameLayout r) { root = r; }

    public void setEnabled(final boolean on) {
        activity.runOnUiThread(new Runnable() { @Override public void run() {
            if (on == wanted) return;
            wanted = on;
            if (!on) stop();
            else if (granted()) start();
            else {
                status = "Falta permiso de camara";
                activity.requestPermissions(new String[]{Manifest.permission.CAMERA}, PERMISSION);
            }
        }});
    }

    public void permissionResult() {
        if (wanted && granted() && resumed) start();
        else if (!granted()) status = "Permiso de camara denegado";
    }

    private boolean granted() {
        return activity.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    public void resume() { resumed = true; if (wanted && web == null && granted()) start(); }

    /** Al salir de la app se suelta la camara. */
    public void pause() { resumed = false; stop(); }

    private void start() {
        if (web != null || root == null) return;
        status = "Cargando...";
        web = new WebView(activity);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(this, "MQ");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return serve(r.getUrl().toString());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest r) {
                if (r.getOrigin().toString().startsWith("https://mq.local"))
                    r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                else r.deny();
            }
        });
        root.addView(web, 0, new FrameLayout.LayoutParams(320, 240));
        web.loadUrl(ORIGIN + "index.html?" + (external != null ? "ar" : "cam") + (precise ? "-full" : "-lite"));
    }

    private WebResourceResponse serve(String url) {
        if (url.startsWith(ORIGIN)) {
            String name = url.substring(ORIGIN.length()).split("\\?")[0];
            String mime = name.endsWith(".html") ? "text/html" : name.endsWith(".js") ? "application/javascript"
                    : name.endsWith(".wasm") ? "application/wasm" : "application/octet-stream";
            try {
                return new WebResourceResponse(mime, null, activity.getAssets().open("hands/" + name));
            } catch (IOException e) {
                // cae al bloqueo
            }
        }
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }

    private void stop() {
        status = wanted ? "En pausa" : "Apagadas";
        synchronized (this) { points = null; }
        if (web == null) return;
        root.removeView(web);
        web.destroy();
        web = null;
    }

    @JavascriptInterface public void onStatus(String s) { status = s.equals("ok") ? "Activas" : s; }

    @JavascriptInterface public void onHand(String csv, float asp) {
        float[] p = null;
        if (csv.length() > 0) {
            String[] n = csv.split(",");
            if (n.length == 63) {
                p = new float[63];
                for (int i = 0; i < 63; i++) p[i] = Float.parseFloat(n[i]);
            }
        }
        long now = SystemClock.elapsedRealtime();
        synchronized (this) {
            points = p;
            aspect = asp;
            stamp = now;
            sample++;
            frames++;
            if (now - fpsStart >= 1000) { fps = frames; frames = 0; fpsStart = now; }
        }
    }

    /** Copia la ultima mano vista (hace menos de 0,4 s). Devuelve el aspecto o 0 si no hay. */
    public synchronized float get(float[] out) {
        if (points == null || SystemClock.elapsedRealtime() - stamp > 400) return 0;
        System.arraycopy(points, 0, out, 0, 63);
        return aspect;
    }
}

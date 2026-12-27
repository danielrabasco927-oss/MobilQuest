package com.mobilequest.ui;

import android.Manifest;
import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.*;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Contenido real de las ventanas: cada una es una Presentation sobre una pantalla
 * virtual privada que dibuja en la textura del motor 3D. Todo corre en el hilo de UI.
 */
public final class AppHost {
    public static final int PICK = 41;

    private static final class Screen {
        VirtualDisplay display;
        Presentation presentation;
        WebView web;
        VideoView video;
        TextView label;
        ImageView image;
        int w, h;
    }

    private final Activity activity;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, Screen> screens = new HashMap<String, Screen>();
    private SpeechRecognizer speech;

    public AppHost(Activity a) { activity = a; }

    private void post(Runnable r) { ui.post(r); }

    private static String home(String type) {
        if (type.equals("youtube")) return "https://m.youtube.com";
        if (type.equals("chatgpt")) return "https://chatgpt.com";
        if (type.equals("maps")) return "https://www.google.com/maps";
        if (type.equals("wiki")) return "https://es.m.wikipedia.org";
        if (type.equals("twitch")) return "https://m.twitch.tv";
        if (type.equals("tiktok")) return "https://www.tiktok.com";
        if (type.equals("translate")) return "https://translate.google.com";
        return "https://duckduckgo.com";
    }

    /** Crea la ventana o, si ya existe, la reconecta a una superficie nueva. */
    public void open(final String type, final Surface surface, final int w, final int h) {
        post(new Runnable() { @Override public void run() {
            Screen s = screens.get(type);
            if (s != null) { s.display.setSurface(surface); return; }
            try {
                s = new Screen();
                s.w = w; s.h = h;
                DisplayManager dm = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
                s.display = dm.createVirtualDisplay("mq-" + type, w, h, w * 240 / 1280, surface,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                                | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION);
                s.presentation = new Presentation(activity, s.display.getDisplay());
                s.presentation.getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
                Context c = s.presentation.getContext();
                if (type.equals("media")) media(s, c); else web(s, c, type);
                s.presentation.show();
                screens.put(type, s);
                if (type.equals("media")) show();
            } catch (Exception e) {
                if (s != null && s.display != null) s.display.release();
                toast("No se pudo crear la ventana: " + e.getMessage());
            }
        }});
    }

    private void web(Screen s, Context c, String type) {
        s.web = new WebView(c);
        WebSettings ws = s.web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        s.web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return !url.startsWith("https://") && !url.startsWith("http://");
            }
        });
        s.web.loadUrl(home(type));
        s.presentation.setContentView(s.web);
    }

    private void media(final Screen s, Context c) {
        FrameLayout f = new FrameLayout(c);
        f.setBackgroundColor(0xFF000000);
        s.video = new VideoView(c);
        f.addView(s.video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        s.label = new TextView(c);
        s.label.setTextColor(0xFFFFFFFF);
        s.label.setTextSize(24);
        s.label.setGravity(Gravity.CENTER);
        s.label.setText("Pulsa \"Abrir archivo\" para elegir un video, cancion, foto o texto");
        s.image = new ImageView(c);
        s.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        f.addView(s.image);
        f.addView(s.label);
        s.video.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer m, int a, int b) {
                s.label.setText("Este archivo no se puede reproducir");
                s.label.setVisibility(View.VISIBLE);
                return true;
            }
        });
        s.presentation.setContentView(f);
    }

    public void close(final String type) {
        post(new Runnable() { @Override public void run() { destroy(type); } });
    }

    private void destroy(String type) {
        Screen s = screens.remove(type);
        if (s == null) return;
        if (s.video != null) s.video.stopPlayback();
        s.presentation.dismiss();
        if (s.web != null) { s.web.loadUrl("about:blank"); s.web.destroy(); }
        s.display.release();
    }

    public void closeAll() {
        ui.removeCallbacksAndMessages(null);
        for (String t : new ArrayList<String>(screens.keySet())) destroy(t);
        if (speech != null) { speech.destroy(); speech = null; }
    }

    public void pause(boolean paused) {
        for (Screen s : screens.values()) {
            if (s.web != null) { if (paused) s.web.onPause(); else s.web.onResume(); }
            if (s.video != null && paused) s.video.pause();
        }
    }

    public void click(final String type, final float x, final float y) {
        post(new Runnable() { @Override public void run() {
            Screen s = screens.get(type);
            if (s == null) return;
            long t = SystemClock.uptimeMillis();
            touch(s, t, t, MotionEvent.ACTION_DOWN, x * s.w, y * s.h);
            touch(s, t, t + 60, MotionEvent.ACTION_UP, x * s.w, y * s.h);
        }});
    }

    private static void touch(Screen s, long down, long now, int action, float x, float y) {
        MotionEvent e = MotionEvent.obtain(down, now, action, x, y, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        s.presentation.getWindow().getDecorView().dispatchTouchEvent(e);
        e.recycle();
    }

    /** Desplazamiento simulando un deslizamiento (funciona tambien en paneles internos). */
    public void scroll(final String type, final int dir) {
        post(new Runnable() { @Override public void run() {
            final Screen s = screens.get(type);
            if (s == null) return;
            final long down = SystemClock.uptimeMillis();
            final float x = s.w / 2f, y0 = s.h * (.5f + .25f * dir), y1 = s.h * (.5f - .25f * dir);
            touch(s, down, down, MotionEvent.ACTION_DOWN, x, y0);
            for (int i = 1; i <= 12; i++) {
                final int step = i;
                ui.postDelayed(new Runnable() { @Override public void run() {
                    if (screens.get(type) != s) return;
                    float y = y0 + (y1 - y0) * Math.min(step, 10) / 10f; // pausa final: sin inercia
                    touch(s, down, SystemClock.uptimeMillis(), step == 12 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE, x, y);
                }}, i * 25);
            }
        }});
    }

    public void command(final String type, final String cmd) {
        post(new Runnable() { @Override public void run() {
            Screen s = screens.get(type);
            if (cmd.equals("open")) { pick("files"); return; }
            if (s == null) return;
            if (cmd.equals("external")) external(s.web.getUrl() == null ? home(type) : s.web.getUrl());
            else if (cmd.equals("back")) { if (s.web.canGoBack()) s.web.goBack(); }
            else if (cmd.equals("playpause")) {
                if (s.video != null) { if (s.video.isPlaying()) s.video.pause(); else s.video.start(); }
                else s.web.evaluateJavascript("(function(){var v=document.querySelector('video');"
                        + "if(v){v.paused?v.play():v.pause();}})()", null);
            } else if (s.video != null && (cmd.equals("rew") || cmd.equals("ff"))) {
                s.video.seekTo(Math.max(0, s.video.getCurrentPosition() + (cmd.equals("ff") ? 10000 : -10000)));
            }
        }});
    }

    public void type(final String type, final String text) {
        post(new Runnable() { @Override public void run() {
            Screen s = screens.get(type);
            if (s != null && s.web != null)
                s.web.evaluateJavascript("document.execCommand('insertText',false," + JSONObject.quote(text) + ")", null);
        }});
    }

    public void key(final String type, final int code) {
        post(new Runnable() { @Override public void run() {
            Screen s = screens.get(type);
            if (s == null || s.web == null) return;
            s.web.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            s.web.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        }});
    }

    private void external(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast("No hay ninguna app que pueda abrirlo");
        }
    }

    public void pickFile(final String kind) { post(new Runnable() { @Override public void run() { pick(kind); } }); }

    private void pick(String kind) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, kind.equals("gallery")
                ? new String[]{"image/*", "video/*"} : new String[]{"image/*", "video/*", "audio/*", "text/*"});
        toast("Saca el movil de las gafas para elegir el archivo");
        try { activity.startActivityForResult(i, PICK); } catch (Exception e) { toast("No hay selector de archivos"); }
    }

    private Uri pending;

    /** El selector puede volver antes de que exista la ventana: se guarda hasta entonces. */
    public void picked(final Uri uri) {
        post(new Runnable() { @Override public void run() { pending = uri; show(); } });
    }

    private void show() {
        Screen s = screens.get("media");
        if (s == null || pending == null) return;
        Uri uri = pending;
        pending = null;
        String mime = activity.getContentResolver().getType(uri);
        if (mime == null) mime = "";
        s.video.stopPlayback();
        s.video.setVisibility(View.GONE);
        s.image.setVisibility(View.GONE);
        s.label.setVisibility(View.GONE);
        s.label.setGravity(Gravity.CENTER);
        try {
            if (mime.startsWith("image")) {
                s.image.setImageBitmap(decode(uri, s.w, s.h));
                s.image.setVisibility(View.VISIBLE);
            } else if (mime.startsWith("text")) {
                byte[] bytes = new byte[6000];
                java.io.InputStream in = activity.getContentResolver().openInputStream(uri);
                int n = 0, r;
                try {
                    while (n < bytes.length && (r = in.read(bytes, n, bytes.length - n)) > 0) n += r;
                } finally { in.close(); }
                s.label.setGravity(Gravity.TOP | Gravity.LEFT);
                s.label.setText(new String(bytes, 0, n, "UTF-8"));
                s.label.setVisibility(View.VISIBLE);
            } else {
                if (mime.startsWith("audio")) {
                    s.label.setText("Reproduciendo audio");
                    s.label.setVisibility(View.VISIBLE);
                }
                s.video.setVisibility(View.VISIBLE);
                s.video.setVideoURI(uri);
                s.video.start();
            }
        } catch (Exception e) {
            s.label.setText("No se puede abrir este archivo");
            s.label.setVisibility(View.VISIBLE);
        }
    }

    private Bitmap decode(Uri uri, int w, int h) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        java.io.InputStream in = activity.getContentResolver().openInputStream(uri);
        try { BitmapFactory.decodeStream(in, null, o); } finally { in.close(); }
        o.inSampleSize = 1;
        while (o.outWidth / o.inSampleSize > w * 2 || o.outHeight / o.inSampleSize > h * 2) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        in = activity.getContentResolver().openInputStream(uri);
        try { return BitmapFactory.decodeStream(in, null, o); } finally { in.close(); }
    }

    public void dictate(final String type) {
        post(new Runnable() { @Override public void run() {
            if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                toast("El microfono solo se usa para dictar. Saca el movil, acepta el permiso y pulsa Dictar otra vez");
                activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
                return;
            }
            if (!SpeechRecognizer.isRecognitionAvailable(activity)) { toast("Este movil no tiene dictado por voz"); return; }
            if (speech != null) speech.destroy();
            speech = SpeechRecognizer.createSpeechRecognizer(activity);
            speech.setRecognitionListener(new RecognitionListener() {
                @Override public void onResults(Bundle b) {
                    ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (r != null && !r.isEmpty()) AppHost.this.type(type, r.get(0));
                }
                @Override public void onError(int e) { toast("No te he entendido (error " + e + ")"); }
                @Override public void onReadyForSpeech(Bundle b) { toast("Habla ahora"); }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float f) {}
                @Override public void onBufferReceived(byte[] b) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onPartialResults(Bundle b) {}
                @Override public void onEvent(int t, Bundle b) {}
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            speech.startListening(i);
        }});
    }

    private void toast(String m) { Toast.makeText(activity, m, Toast.LENGTH_LONG).show(); }
}

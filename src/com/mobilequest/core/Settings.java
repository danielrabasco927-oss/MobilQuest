package com.mobilequest.core;

import android.content.Context;
import android.content.SharedPreferences;

/** Ajustes persistentes. */
public final class Settings {
    private final SharedPreferences p;
    public volatile boolean vr, distortion, hands;
    public volatile float dwell, lensMm, ipd;
    public volatile int theme, quality, env, bestScore, menuSize, pinch;
    public volatile boolean autoQuality, saver, gazeSelect, bigReticle, contrast, calm, feedback, pinchScroll;
    public volatile boolean precise;
    public volatile int reach;
    public volatile boolean seeThrough, fillView;
    public final Controls controls = new Controls();
    private java.util.Set<String> favorites;
    public volatile String objects, blocks;
    public volatile int bestTag;

    public Settings(Context c) {
        p = c.getSharedPreferences("mq", Context.MODE_PRIVATE);
        vr = p.getBoolean("vr", true);
        hands = p.getBoolean("hands", false);
        distortion = p.getBoolean("distortion", true);
        dwell = p.getFloat("dwell", 1.5f);
        lensMm = p.getFloat("lensMm", 63f);
        ipd = p.getFloat("ipd", 0.064f);
        theme = p.getInt("theme", 0);
        quality = p.getInt("quality", 1);
        env = p.getInt("env", 0);
        bestScore = p.getInt("best", 0);
        menuSize = p.getInt("menuSize", 0);
        pinch = p.getInt("pinch", 1);
        autoQuality = p.getBoolean("auto", true);
        saver = p.getBoolean("saver", false);
        gazeSelect = p.getBoolean("gaze", true);
        bigReticle = p.getBoolean("bigReticle", false);
        contrast = p.getBoolean("contrast", false);
        calm = p.getBoolean("calm", false);
        feedback = p.getBoolean("feedback", true);
        pinchScroll = p.getBoolean("pinchScroll", true);
        controls.read(p.getString("keys", ""));
        precise = p.getBoolean("precise", true);
        reach = p.getInt("reach", 1);
        seeThrough = p.getBoolean("seeThrough", true);
        fillView = p.getBoolean("fillView", true);
        objects = p.getString("objects", "");
        blocks = p.getString("blocks", "");
        bestTag = p.getInt("bestTag", 0);
        favorites = new java.util.HashSet<String>(p.getStringSet("favorites", new java.util.HashSet<String>()));
    }

    public java.util.Set<String> favorites() { return favorites; }

    public void toggleFavorite(String pkg) {
        if (!favorites.remove(pkg)) favorites.add(pkg);
        save();
    }

    public void saveWindow(VWindow w) {
        p.edit().putFloat(w.type + ".y", w.y).putFloat(w.type + ".d", w.distance)
                .putFloat(w.type + ".s", w.scale).apply();
    }

    public void loadWindow(VWindow w) {
        w.y = p.getFloat(w.type + ".y", w.y);
        w.distance = p.getFloat(w.type + ".d", w.distance);
        w.scale = p.getFloat(w.type + ".s", w.scale);
    }

    public void save() {
        p.edit().putBoolean("fillView", fillView).putBoolean("seeThrough", seeThrough).putBoolean("precise", precise).putInt("reach", reach).putInt("menuSize", menuSize).putInt("pinch", pinch).putBoolean("auto", autoQuality)
                .putBoolean("saver", saver).putBoolean("gaze", gazeSelect).putBoolean("bigReticle", bigReticle)
                .putBoolean("contrast", contrast).putBoolean("calm", calm).putBoolean("feedback", feedback)
                .putBoolean("pinchScroll", pinchScroll).putString("keys", controls.write())
                .putBoolean("hands", hands).putBoolean("vr", vr).putBoolean("distortion", distortion)
                .putFloat("dwell", dwell).putFloat("lensMm", lensMm).putFloat("ipd", ipd)
                .putInt("theme", theme).putInt("quality", quality).putInt("env", env).putInt("best", bestScore)
                .putString("objects", objects).putString("blocks", blocks).putInt("bestTag", bestTag).putStringSet("favorites", new java.util.HashSet<String>(favorites)).apply();
    }
}

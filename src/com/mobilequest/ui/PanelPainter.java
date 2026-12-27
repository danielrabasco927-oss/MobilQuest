package com.mobilequest.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.mobilequest.core.Panel;

/** Dibuja cada panel (fondo, icono vectorial y texto) en un bitmap. */
public final class PanelPainter {
    private static final float PPU = 400; // pixeles por metro virtual

    public static Bitmap paint(Panel p, int accent) { return paint(p, accent, false); }

    public static Bitmap paint(Panel p, int accent, boolean contrast) {
        int w = Math.round(p.width * PPU), h = Math.round(p.height * PPU);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r = new RectF(3, 3, w - 3, h - 3);
        q.setColor(contrast ? 0xFF000000 : p.clickable ? 0xE6141A38 : 0xC00B0F24);
        c.drawRoundRect(r, 30, 30, q);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeWidth(4);
        q.setColor(contrast ? 0xFFFFFF00 : accent);
        if (contrast) q.setStrokeWidth(8);
        c.drawRoundRect(r, 30, 30, q);
        q.setStyle(Paint.Style.FILL);
        q.setTextAlign(Paint.Align.CENTER);

        if (p.id.equals("body")) {
            q.setColor(0xFFE8EEFF);
            q.setTextSize(30);
            String[] lines = p.subtitle.split("\n");
            for (int i = 0; i < lines.length; i++) fit(c, q, lines[i], w / 2f, 50 + i * 44, w - 40);
            return b;
        }
        boolean icon = p.icon.length() > 0 || p.image != null;
        if (p.image != null) {
            float r2 = h * 0.24f;
            c.drawBitmap((Bitmap) p.image, null, new RectF(w / 2f - r2, h * 0.34f - r2, w / 2f + r2, h * 0.34f + r2),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
        } else if (p.id.startsWith("g.hit")) {
            drawIcon(c, "target", w / 2f, h / 2f, h * 0.38f, 0xFFFF5577);
            return b;
        } else if (icon) drawIcon(c, p.icon, w / 2f, h * 0.34f, h * 0.20f, accent);
        q.setColor(0xFFFFFFFF);
        q.setTypeface(Typeface.DEFAULT_BOLD);
        q.setTextSize(icon ? 32 : Math.min(h * (p.subtitle.length() > 0 ? .4f : .42f), 110));
        if (p.id.equals("w.screen")) return b;
        float ty = icon ? h * (p.subtitle.length() > 0 ? 0.73f : 0.82f) : h * (p.subtitle.length() > 0 ? 0.48f : 0.64f);
        fit(c, q, p.title, w / 2f, ty, w - 24);
        q.setTypeface(Typeface.DEFAULT);
        q.setColor(contrast ? 0xFFFFFF00 : 0xFFA9B8E8);
        q.setTextSize(26);
        fit(c, q, p.subtitle, w / 2f, icon ? h * 0.91f : h * 0.82f, w - 24);
        return b;
    }

    private static void fit(Canvas c, Paint q, String t, float x, float y, float max) {
        float size = q.getTextSize(), m = q.measureText(t);
        if (m > max) q.setTextSize(size * max / m);
        c.drawText(t, x, y, q);
        q.setTextSize(size);
    }

    /** Iconos en coordenadas -1..1. */
    private static void drawIcon(Canvas c, String n, float cx, float cy, float s, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStrokeWidth(0.16f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.save();
        c.translate(cx, cy);
        c.scale(s, s);
        p.setStyle(Paint.Style.STROKE);
        Path a = new Path();
        if (n.equals("grid")) {
            for (int i = 0; i < 4; i++) {
                float x = i % 2 == 0 ? -0.9f : 0.15f, y = i < 2 ? -0.9f : 0.15f;
                c.drawRoundRect(new RectF(x, y, x + 0.75f, y + 0.75f), 0.15f, 0.15f, p);
            }
        } else if (n.equals("pad")) {
            c.drawRoundRect(new RectF(-1.2f, -0.6f, 1.2f, 0.6f), 0.55f, 0.55f, p);
            c.drawLine(-0.75f, 0, -0.25f, 0, p); c.drawLine(-0.5f, -0.25f, -0.5f, 0.25f, p);
            c.drawCircle(0.45f, 0.12f, 0.08f, p); c.drawCircle(0.75f, -0.15f, 0.08f, p);
        } else if (n.equals("play")) {
            c.drawRoundRect(new RectF(-1.2f, -0.85f, 1.2f, 0.85f), 0.35f, 0.35f, p);
            a.moveTo(-0.3f, -0.4f); a.lineTo(0.45f, 0); a.lineTo(-0.3f, 0.4f); a.close();
        } else if (n.equals("globe")) {
            c.drawCircle(0, 0, 1, p); c.drawOval(new RectF(-0.45f, -1, 0.45f, 1), p); c.drawLine(-1, 0, 1, 0, p);
        } else if (n.equals("chat")) {
            c.drawRoundRect(new RectF(-1.1f, -0.9f, 1.1f, 0.55f), 0.4f, 0.4f, p);
            a.moveTo(-0.6f, 0.55f); a.lineTo(-0.7f, 1f); a.lineTo(-0.1f, 0.55f);
        } else if (n.equals("timer")) {
            c.drawCircle(0, 0.1f, 0.9f, p); c.drawLine(0, 0.1f, 0, -0.4f, p); c.drawLine(-0.3f, -1.05f, 0.3f, -1.05f, p);
        } else if (n.equals("note")) {
            c.drawCircle(-0.45f, 0.65f, 0.32f, p); a.moveTo(-0.13f, 0.65f); a.lineTo(-0.13f, -0.9f); a.lineTo(0.75f, -0.6f);
        } else if (n.equals("folder")) {
            a.moveTo(-1.1f, -0.75f); a.lineTo(-0.3f, -0.75f); a.lineTo(-0.05f, -0.45f); a.lineTo(1.1f, -0.45f);
            a.lineTo(1.1f, 0.8f); a.lineTo(-1.1f, 0.8f); a.close();
        } else if (n.equals("camera")) {
            c.drawRoundRect(new RectF(-1.15f, -0.65f, 1.15f, 0.85f), 0.25f, 0.25f, p); c.drawCircle(0, 0.1f, 0.42f, p);
            c.drawLine(-0.4f, -0.9f, 0.4f, -0.9f, p);
        } else if (n.equals("image")) {
            c.drawRect(-1.1f, -0.85f, 1.1f, 0.85f, p); a.moveTo(-1.1f, 0.6f); a.lineTo(-0.3f, -0.15f);
            a.lineTo(0.25f, 0.4f); a.lineTo(0.6f, 0.1f); a.lineTo(1.1f, 0.55f); c.drawCircle(0.5f, -0.4f, 0.18f, p);
        } else if (n.equals("gear")) {
            c.drawCircle(0, 0, 0.62f, p); c.drawCircle(0, 0, 0.2f, p);
            for (int i = 0; i < 8; i++) {
                float x = (float) Math.cos(i * Math.PI / 4), y = (float) Math.sin(i * Math.PI / 4);
                c.drawLine(x * 0.7f, y * 0.7f, x, y, p);
            }
        } else if (n.equals("palette")) {
            c.drawCircle(0, 0, 1, p);
            c.drawCircle(-0.45f, -0.25f, 0.12f, p); c.drawCircle(0.05f, -0.55f, 0.12f, p); c.drawCircle(0.5f, -0.15f, 0.12f, p);
        } else if (n.equals("phone")) {
            c.drawRoundRect(new RectF(-0.6f, -1.05f, 0.6f, 1.05f), 0.2f, 0.2f, p); c.drawLine(-0.15f, 0.75f, 0.15f, 0.75f, p);
        } else if (n.equals("back")) {
            a.moveTo(0.1f, -0.8f); a.lineTo(-0.9f, 0); a.lineTo(0.1f, 0.8f); c.drawLine(-0.9f, 0, 1, 0, p);
        } else if (n.equals("target")) {
            c.drawCircle(0, 0, 0.6f, p); c.drawLine(0, -1.1f, 0, -0.6f, p); c.drawLine(0, 1.1f, 0, 0.6f, p);
            c.drawLine(-1.1f, 0, -0.6f, 0, p); c.drawLine(1.1f, 0, 0.6f, 0, p);
        } else if (n.equals("glasses")) {
            c.drawRoundRect(new RectF(-1.25f, -0.55f, 1.25f, 0.55f), 0.2f, 0.2f, p);
            c.drawCircle(-0.55f, 0, 0.25f, p); c.drawCircle(0.55f, 0, 0.25f, p);
        } else if (n.equals("hand")) {
            for (int i = 0; i < 4; i++) c.drawLine(-0.5f + i * 0.35f, 0.2f, -0.5f + i * 0.35f, i == 0 || i == 3 ? -0.6f : -0.95f, p);
            c.drawLine(-0.5f, 0.45f, -0.95f, -0.05f, p);
            c.drawRoundRect(new RectF(-0.55f, 0.15f, 0.6f, 1f), 0.35f, 0.35f, p);
        } else if (n.equals("eye")) {
            c.drawOval(new RectF(-1.15f, -0.6f, 1.15f, 0.6f), p); c.drawCircle(0, 0, 0.3f, p);
        } else {
            c.drawLine(-0.8f, 0, 0.8f, 0, p);
            if (n.equals("plus")) c.drawLine(0, -0.8f, 0, 0.8f, p);
        }
        c.drawPath(a, p);
        c.restore();
    }
}

package com.mobilequest.render;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.graphics.YuvImage;
import android.hardware.Camera;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.Matrix;
import android.util.Base64;
import java.io.ByteArrayOutputStream;

/**
 * Vista de la camara trasera como fondo (modo AR). Tambien entrega fotogramas JPEG al
 * detector de manos, porque Android solo deja abrir la camara una vez.
 */
@SuppressWarnings("deprecation")
public final class Passthrough implements Camera.PreviewCallback {
    private Camera camera;
    private SurfaceTexture texture;
    int textureId;
    final float[] matrix = new float[16];
    private volatile boolean fresh;
    float hfov = 65, aspect = 16f / 9;
    boolean flipped;
    public volatile boolean wantFrames;
    private volatile byte[] last;
    private int width, height;

    boolean running() { return camera != null; }

    /** Hilo GL. Devuelve false si la camara no se puede abrir. */
    boolean start(int displayRotation) {
        if (camera != null) return true;
        try {
            int id = 0;
            Camera.CameraInfo info = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; }
            }
            Camera.getCameraInfo(id, info);
            flipped = (info.orientation - displayRotation * 90 + 360) % 360 == 180;
            camera = Camera.open(id);
            Camera.Parameters p = camera.getParameters();
            Camera.Size best = p.getPreviewSize();
            // 4:3 ve mas arriba y abajo (suelo y obstaculos) que 16:9.
            int bestScore = 0;
            for (Camera.Size s : p.getSupportedPreviewSizes()) {
                int score = s.width > 1280 ? 0 : (s.width * 3 == s.height * 4 && s.width >= 640 ? 10000 : 0) + s.width;
                if (score > bestScore) { bestScore = score; best = s; }
            }
            p.setPreviewSize(best.width, best.height);
            p.setPreviewFormat(ImageFormat.NV21);
            if (p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO))
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
            camera.setParameters(p);
            width = best.width; height = best.height;
            aspect = width / (float) height;
            float f = p.getHorizontalViewAngle();
            if (f > 30 && f < 120) hfov = f;

            int[] t = new int[1];
            GLES20.glGenTextures(1, t, 0);
            textureId = t[0];
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            Matrix.setIdentityM(matrix, 0);
            texture = new SurfaceTexture(textureId);
            texture.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() {
                @Override public void onFrameAvailable(SurfaceTexture s) { fresh = true; }
            });
            camera.setPreviewTexture(texture);
            if (wantFrames) camera.setPreviewCallback(this); // solo para las manos
            camera.startPreview();
            return true;
        } catch (Exception e) {
            stop();
            return false;
        }
    }

    void update() {
        if (camera != null && fresh) {
            fresh = false;
            texture.updateTexImage();
            texture.getTransformMatrix(matrix);
        }
    }

    public synchronized void stop() {
        last = null;
        if (camera != null) {
            camera.setPreviewCallback(null);
            camera.stopPreview();
            camera.release();
            camera = null;
        }
        if (texture != null) { texture.release(); texture = null; }
        if (textureId != 0) { GLES20.glDeleteTextures(1, new int[]{textureId}, 0); textureId = 0; }
    }

    @Override public void onPreviewFrame(byte[] data, Camera c) { if (wantFrames) last = data; }

    /** Ultimo fotograma como JPEG en base64 (reducido), o "" si no hay uno nuevo. */
    public String jpeg() {
        byte[] d = last;
        last = null;
        if (d == null || width == 0) return "";
        // Submuestreo NV21 a la mitad o a un cuarto antes de comprimir.
        int step = width > 640 ? 2 : 1, w = width / step & ~1, h = height / step & ~1;
        byte[] out = new byte[w * h * 3 / 2];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) out[y * w + x] = d[y * step * width + x * step];
        for (int y = 0; y < h / 2; y++)
            for (int x = 0; x < w; x += 2) {
                int src = width * height + y * step * width + x * step, dst = w * h + y * w + x;
                out[dst] = d[src];
                out[dst + 1] = d[src + 1];
            }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new YuvImage(out, ImageFormat.NV21, w, h, null).compressToJpeg(new Rect(0, 0, w, h), 70, bytes);
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
    }
}

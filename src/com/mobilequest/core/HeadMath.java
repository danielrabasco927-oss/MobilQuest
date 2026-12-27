package com.mobilequest.core;

/** Matematicas puras (sin Android) para orientacion de cabeza. Matrices 3x3 por filas. */
public final class HeadMath {
    private HeadMath() {}

    /**
     * Camara -> escena (Y arriba, -Z al frente) a partir de la matriz dispositivo -> mundo
     * del sensor (Z arriba). displayRotation: 0..3 igual que Surface.ROTATION_*.
     */
    public static void cameraToScene(float[] dev, int displayRotation, float[] out) {
        float[] right, up;
        switch (displayRotation) {
            case 1:  right = new float[]{0, -1, 0}; up = new float[]{1, 0, 0}; break;
            case 2:  right = new float[]{-1, 0, 0}; up = new float[]{0, -1, 0}; break;
            case 3:  right = new float[]{0, 1, 0};  up = new float[]{-1, 0, 0}; break;
            default: right = new float[]{1, 0, 0};  up = new float[]{0, 1, 0};
        }
        float[][] cols = {right, up, {0, 0, 1}};
        for (int c = 0; c < 3; c++) {
            float x = dot(dev, 0, cols[c]), y = dot(dev, 3, cols[c]), z = dot(dev, 6, cols[c]);
            out[c] = x;       // fila 0
            out[3 + c] = z;   // fila 1: arriba = Z del mundo
            out[6 + c] = -y;  // fila 2
        }
    }

    private static float dot(float[] m, int row, float[] v) {
        return m[row] * v[0] + m[row + 1] * v[1] + m[row + 2] * v[2];
    }

    /** Guinada del vector al frente; positiva = mirando a la derecha. */
    public static float yawOf(float[] m) {
        return (float) Math.atan2(-m[2], m[8]);
    }

    /** Resta una guinada: tras recentrar(m, yawOf(m)) se mira a -Z. */
    public static void recenter(float[] m, float yaw, float[] out) {
        float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
        for (int i = 0; i < 3; i++) {
            float x = m[i], y = m[3 + i], z = m[6 + i];
            out[i] = x * c + z * s;
            out[3 + i] = y;
            out[6 + i] = -x * s + z * c;
        }
    }

    /** Camara -> escena para control manual (modo tactil o sin sensores). */
    public static void fromYawPitch(float yaw, float pitch, float[] out) {
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        out[0] = cy; out[1] = -sy * sp; out[2] = -sy * cp;
        out[3] = 0;  out[4] = cp;       out[5] = -sp;
        out[6] = sy; out[7] = cy * sp;  out[8] = cy * cp;
    }
}

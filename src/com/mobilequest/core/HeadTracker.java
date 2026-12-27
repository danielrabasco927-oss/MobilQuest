package com.mobilequest.core;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Seguimiento de cabeza (3 grados de libertad). */
public final class HeadTracker implements SensorEventListener {
    public enum Mode { GYRO, ACCEL_COMPASS, NONE }

    private final SensorManager sm;
    private final Sensor sensor;
    public final Mode mode;
    private final float[] dev = new float[9];
    private boolean ready;
    private final float[] v = new float[4];

    public HeadTracker(Context c) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        boolean gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null;
        // GAME_ROTATION_VECTOR no usa la brujula: evita saltos por imanes del visor.
        Sensor s = gyro ? sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) : null;
        if (s == null && gyro) s = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        Mode m = Mode.GYRO;
        if (s == null) {
            s = sm.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR);
            m = s == null ? Mode.NONE : Mode.ACCEL_COMPASS;
        }
        sensor = s;
        mode = m;
    }

    public void start() {
        if (sensor != null) sm.registerListener(this, sensor, 11111); // ~90 Hz
    }

    public void stop() { sm.unregisterListener(this); }

    public synchronized boolean get(float[] out) {
        if (ready) System.arraycopy(dev, 0, out, 0, 9);
        return ready;
    }

    @Override public synchronized void onSensorChanged(SensorEvent e) {
        System.arraycopy(e.values, 0, v, 0, Math.min(4, e.values.length));
        if (e.values.length < 4)
            v[3] = (float) Math.sqrt(Math.max(0, 1 - v[0] * v[0] - v[1] * v[1] - v[2] * v[2]));
        SensorManager.getRotationMatrixFromVector(dev, v);
        ready = true;
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}
}

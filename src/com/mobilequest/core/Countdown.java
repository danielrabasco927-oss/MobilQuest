package com.mobilequest.core;

/** Temporizador y cronometro (tiempos en milisegundos de un reloj monotono). */
public final class Countdown {
    public long duration = 5 * 60000L;
    private long left = duration, endAt, swBase, swStart;
    private boolean running, swRunning;

    public boolean running() { return running; }
    public boolean stopwatchRunning() { return swRunning; }
    public long left(long now) { return running ? Math.max(0, endAt - now) : left; }

    public void add(long ms, long now) {
        long v = Math.max(0, Math.min(180 * 60000L, left(now) + ms));
        if (running) endAt = now + v; else { left = v; duration = v; }
    }

    public void toggle(long now) {
        if (running) { left = left(now); running = false; }
        else if (left > 0) { endAt = now + left; running = true; }
    }

    public void reset() { running = false; left = duration > 0 ? duration : 5 * 60000L; }

    /** true una unica vez, cuando llega a cero. */
    public boolean finished(long now) {
        if (!running || now < endAt) return false;
        running = false; left = 0;
        return true;
    }

    public long stopwatch(long now) { return swBase + (swRunning ? now - swStart : 0); }
    public void toggleStopwatch(long now) {
        if (swRunning) swBase = stopwatch(now); else swStart = now;
        swRunning = !swRunning;
    }
    public void resetStopwatch() { swRunning = false; swBase = 0; }

    public static String format(long ms) {
        long s = (ms + 999) / 1000;
        return (s >= 3600 ? s / 3600 + ":" : "") + two(s / 60 % 60) + ":" + two(s % 60);
    }
    private static String two(long v) { return v < 10 ? "0" + v : "" + v; }
}

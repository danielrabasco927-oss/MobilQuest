package com.mobilequest.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Build;

/** Guarda el ultimo fallo en el propio movil para poder copiarlo y enviarlo. No se envia solo. */
public final class CrashLog {
    public static void install(Context c) {
        final SharedPreferences p = c.getApplicationContext().getSharedPreferences("crash", Context.MODE_PRIVATE);
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        if (previous instanceof Handler) return;
        Thread.setDefaultUncaughtExceptionHandler(new Handler(p, previous));
    }

    private static final class Handler implements Thread.UncaughtExceptionHandler {
        private final SharedPreferences p;
        private final Thread.UncaughtExceptionHandler next;
        Handler(SharedPreferences p, Thread.UncaughtExceptionHandler next) { this.p = p; this.next = next; }

        @Override public void uncaughtException(Thread t, Throwable e) {
            StringBuilder s = new StringBuilder(Build.MANUFACTURER + " " + Build.MODEL + ", Android "
                    + Build.VERSION.RELEASE + ", hilo " + t.getName() + "\n");
            for (Throwable x = e; x != null && s.length() < 3000; x = x.getCause()) {
                s.append(x).append('\n');
                StackTraceElement[] st = x.getStackTrace();
                for (int i = 0; i < st.length && i < 12; i++) s.append("  ").append(st[i]).append('\n');
            }
            p.edit().putString("last", s.toString()).commit();
            if (next != null) next.uncaughtException(t, e);
        }
    }

    public static void showIfAny(final Activity a) {
        final SharedPreferences p = a.getSharedPreferences("crash", Context.MODE_PRIVATE);
        final String log = p.getString("last", null);
        if (log == null) return;
        p.edit().remove("last").apply();
        new AlertDialog.Builder(a).setTitle("La ultima vez se cerro por un fallo").setMessage(log)
                .setPositiveButton("Copiar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE))
                                .setPrimaryClip(ClipData.newPlainText("fallo", log));
                    }
                }).setNegativeButton("Cerrar", null).show();
    }
}

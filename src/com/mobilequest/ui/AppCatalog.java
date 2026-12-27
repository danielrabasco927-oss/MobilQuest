package com.mobilequest.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.widget.Toast;
import com.mobilequest.core.Library;
import java.util.*;

/** Apps instaladas: lista (en segundo plano), iconos y lanzamiento. */
public final class AppCatalog {
    private final Activity activity;
    private volatile List<Library.Entry> entries;
    public volatile int version;
    private final Map<String, Bitmap> icons = new HashMap<String, Bitmap>();
    private boolean loading;

    public AppCatalog(Activity a) { activity = a; }

    public List<Library.Entry> entries() {
        List<Library.Entry> e = entries;
        return e == null ? new ArrayList<Library.Entry>() : e;
    }

    public boolean ready() { return entries != null; }

    public synchronized void reload() {
        if (loading) return;
        loading = true;
        new Thread() {
            @Override public void run() {
                try { load(); } finally { synchronized (AppCatalog.this) { loading = false; } }
            }
        }.start();
    }

    private void load() {
        PackageManager pm = activity.getPackageManager();
        Set<String> vr = new HashSet<String>();
        Intent cardboard = new Intent(Intent.ACTION_MAIN).addCategory("com.google.intent.category.CARDBOARD");
        for (ResolveInfo r : pm.queryIntentActivities(cardboard, 0)) vr.add(r.activityInfo.packageName);
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = new ArrayList<ResolveInfo>(pm.queryIntentActivities(main, 0));
        found.addAll(pm.queryIntentActivities(cardboard, 0));
        Map<String, Library.Entry> map = new HashMap<String, Library.Entry>();
        for (ResolveInfo r : found) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(activity.getPackageName()) || map.containsKey(pkg)) continue;
            map.put(pkg, new Library.Entry(pkg, r.loadLabel(pm).toString(),
                    isGame(r.activityInfo.applicationInfo), vr.contains(pkg)));
        }
        List<Library.Entry> list = new ArrayList<Library.Entry>(map.values());
        Collections.sort(list, new Comparator<Library.Entry>() {
            @Override public int compare(Library.Entry a, Library.Entry b) { return a.label.compareToIgnoreCase(b.label); }
        });
        entries = list;
        version++;
    }

    @SuppressWarnings("deprecation")
    private static boolean isGame(ApplicationInfo a) {
        if ((a.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return true;
        try { // "category" existe desde Android 8; 0 = juego
            return ApplicationInfo.class.getField("category").getInt(a) == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized Bitmap icon(String pkg) {
        Bitmap b = icons.get(pkg);
        if (b != null) return b;
        try {
            Drawable d = activity.getPackageManager().getApplicationIcon(pkg);
            b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, 96, 96);
            d.draw(new Canvas(b));
            icons.put(pkg, b);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        return b;
    }

    public void launch(final String pkg) {
        activity.runOnUiThread(new Runnable() { @Override public void run() {
            Intent i = activity.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null)
                i = new Intent(Intent.ACTION_MAIN).addCategory("com.google.intent.category.CARDBOARD").setPackage(pkg);
            try {
                activity.startActivity(i);
            } catch (Exception e) {
                Toast.makeText(activity, "No se puede abrir esta app", Toast.LENGTH_LONG).show();
            }
        }});
    }
}

package com.mobilequest.core;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Filtrado y paginacion de la biblioteca de apps. */
public final class Library {
    public static final int ALL = 0, GAMES = 1, FAVORITES = 2, VR = 3, PER_PAGE = 10;

    public static final class Entry {
        public final String pkg, label;
        public final boolean game, vr;
        public Entry(String pkg, String label, boolean game, boolean vr) {
            this.pkg = pkg; this.label = label; this.game = game; this.vr = vr;
        }
    }

    public static List<Entry> filter(List<Entry> all, int tab, String query, Set<String> favorites) {
        String q = plain(query);
        List<Entry> out = new ArrayList<Entry>();
        for (Entry e : all) {
            if (tab == GAMES && !e.game) continue;
            if (tab == FAVORITES && !favorites.contains(e.pkg)) continue;
            if (tab == VR && !e.vr) continue;
            if (plain(e.label).contains(q)) out.add(e);
        }
        return out;
    }

    public static int pages(int count) { return Math.max(1, (count + PER_PAGE - 1) / PER_PAGE); }

    private static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
    }
}

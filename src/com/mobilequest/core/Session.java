package com.mobilequest.core;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Sincroniza Bloques y Pilla-bots. El anfitrion manda; los demas envian su posicion y acciones. */
public final class Session {
    public static final class Player {
        public float x, z, feet = 1;
        public String game = "";
        public int score;
    }

    private final BlockWorld blocks;
    private final TagGame tag;
    private Net net;
    private float timer;
    public final Map<Integer, Player> players = new HashMap<Integer, Player>();
    public String status = "Solo (con bots)";
    private String ownWorld; // el mundo propio se recupera al salir de una sala ajena

    public Session(BlockWorld b, TagGame t) { blocks = b; tag = t; }

    public boolean online() { return net != null; }
    public boolean guest() { return net != null && !net.hosting; }

    public void host() {
        leave();
        net = Net.host();
        status = net.failed ? "No se pudo crear la sala" : "Sala creada: esperando jugadores";
        if (net.failed) net = null;
    }

    public void join(String address) {
        leave();
        ownWorld = blocks.write();
        net = Net.join(address);
        status = "Buscando sala en tu Wi-Fi...";
    }

    public void leave() {
        if (net != null) net.close();
        net = null;
        players.clear();
        if (ownWorld != null) blocks.read(ownWorld);
        ownWorld = null;
        tag.rivals.clear();
        status = "Solo (con bots)";
    }

    /** Cambios hechos por el jugador local en los bloques. */
    public void blockChanged(int[] c) {
        if (net != null && c != null) net.send("B " + c[0] + " " + c[1] + " " + c[2] + " " + c[3]);
    }

    public void worldReset() { if (net != null && net.hosting) net.send("W " + blocks.write()); }

    /** game: "blocks", "tag" o "". Devuelve true si cambia algo visible en los textos. */
    public boolean update(float dt, String game) {
        if (net == null) return false;
        String before = status;
        if (net.failed || (guest() && net.connected && net.peerCount() == 0)) {
            boolean never = net.failed;
            leave();
            status = never ? "No se encontro ninguna sala" : "El anfitrion se ha ido";
            return true;
        }
        Net.Message m;
        boolean changed = false;
        while (net != null && (m = net.poll()) != null) changed |= receive(m);
        if (net == null) return true;
        if (net.hosting) {
            status = "Anfitrion: " + (net.peerCount() + 1) + " jugador(es)";
        } else if (net.connected) status = "Conectado a la sala";
        timer += dt;
        if (timer >= .1f) { // 10 envios por segundo
            timer = 0;
            if (net.hosting) sendState(game);
            else net.send("P " + (game.equals("tag") ? tag.x + " " + tag.z + " 1 tag"
                    : blocks.x + " " + blocks.z + " " + blocks.feet() + " " + (game.length() == 0 ? "-" : game)));
        }
        return changed || !before.equals(status);
    }

    private void sendState(String game) {
        boolean inTag = game.equals("tag");
        StringBuilder s = new StringBuilder("S ");
        s.append(tag.timeLeft).append(' ').append(tag.score);
        for (int i = 0; i < TagGame.BOTS; i++) s.append(' ').append(tag.bx[i]).append(' ').append(tag.bz[i]);
        String state = s.toString();
        for (int id : net.peerIds()) {
            // Cada invitado recibe su marcador y la posicion de los demas.
            Player you = players.get(id);
            net.sendTo(id, state);
            net.sendTo(id, "Y " + (you == null ? 0 : you.score));
            net.sendTo(id, "O 0 " + (inTag ? tag.x : blocks.x) + " " + (inTag ? tag.z : blocks.z) + " "
                    + blocks.feet() + " " + (game.length() == 0 ? "-" : game));
            for (Map.Entry<Integer, Player> e : players.entrySet()) {
                Player p = e.getValue();
                if (e.getKey() != id && p.game.length() > 0)
                    net.sendTo(id, "O " + e.getKey() + " " + p.x + " " + p.z + " " + p.feet + " " + p.game);
            }
        }
    }

    private static float number(String s, float min, float max) {
        float v = Float.parseFloat(s);
        if (Float.isNaN(v)) throw new NumberFormatException();
        return Math.max(min, Math.min(max, v));
    }

    private boolean receive(Net.Message m) {
        if (m.text == null) {
            players.remove(m.peer);
            return true;
        }
        try {
            String[] f = m.text.split(" ");
            if (f[0].equals("HELLO") && net.hosting) {
                players.put(m.peer, new Player());
                net.sendTo(m.peer, "W " + blocks.write());
                return true;
            }
            if (f[0].equals("B") && f.length == 5) {
                int i = Integer.parseInt(f[1]), y = Integer.parseInt(f[2]), k = Integer.parseInt(f[3]);
                int v = Integer.parseInt(f[4]);
                if (y < 1 || v < 0 || v > BlockWorld.NAMES.length) return false;
                blocks.set(i, y, k, v);
                if (net.hosting) net.send(m.text);
                return false;
            }
            if (net.hosting) {
                Player p = players.get(m.peer);
                if (f[0].equals("P") && f.length == 5 && p != null) {
                    boolean inTag = f[4].equals("tag");
                    p.x = number(f[1], -20, 20);
                    p.z = number(f[2], -20, 20);
                    p.feet = number(f[3], 0, BlockWorld.HEIGHT);
                    p.game = f[4].equals("tag") || f[4].equals("blocks") ? f[4] : "";
                    if (inTag && tag.tagAt(p.x, p.z)) { p.score++; return true; }
                }
                return false;
            }
            if (f[0].equals("W") && f.length == 2) blocks.read(f[1]);
            else if (f[0].equals("S") && f.length == 3 + 2 * TagGame.BOTS) {
                boolean ended = tag.timeLeft > 0 && number(f[1], 0, 60) == 0;
                boolean second = (int) Math.ceil(tag.timeLeft) != (int) Math.ceil(number(f[1], 0, 60));
                tag.timeLeft = number(f[1], 0, 60);
                tag.hostScore = (int) number(f[2], 0, 9999);
                for (int i = 0; i < TagGame.BOTS; i++) {
                    tag.bx[i] = number(f[3 + 2 * i], -20, 20);
                    tag.bz[i] = number(f[4 + 2 * i], -20, 20);
                }
                return ended || second;
            } else if (f[0].equals("Y") && f.length == 2) {
                int v = (int) number(f[1], 0, 9999);
                boolean c = v != tag.score;
                tag.score = v;
                return c;
            } else if (f[0].equals("O") && f.length == 6) {
                int id = (int) number(f[1], 0, 99);
                Player p = players.get(id);
                if (p == null) players.put(id, p = new Player());
                p.x = number(f[2], -20, 20);
                p.z = number(f[3], -20, 20);
                p.feet = number(f[4], 0, BlockWorld.HEIGHT);
                p.game = f[5];
                if (players.size() > Net.MAX_PEERS) {
                    Iterator<Integer> it = players.keySet().iterator();
                    it.next();
                    it.remove();
                }
            }
        } catch (NumberFormatException e) {
            // mensaje mal formado: se ignora
        }
        return false;
    }
}

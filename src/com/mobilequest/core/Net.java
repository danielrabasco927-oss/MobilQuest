package com.mobilequest.core;

import java.io.*;
import java.net.*;
import java.nio.charset.Charset;
import java.util.*;
import java.util.concurrent.*;

/** Red local: un movil hace de anfitrion (TCP) y se descubre por difusion UDP. Sin servidores. */
public final class Net {
    public static final int PORT = 47801, DISCOVERY = 47800, MAX_PEERS = 3, MAX_LINE = 4000;
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final String ASK = "MOBILEQUEST1?", ANSWER = "MOBILEQUEST1!";

    public static final class Message {
        public final int peer;
        public final String text; // null = el peer se ha ido
        Message(int peer, String text) { this.peer = peer; this.text = text; }
    }

    private final class Peer {
        final int id;
        final Socket socket;
        final LinkedBlockingQueue<String> out = new LinkedBlockingQueue<String>(256);
        Thread writer;
        Peer(int id, Socket s) { this.id = id; this.socket = s; }

        void start() {
            writer = thread(new Runnable() { @Override public void run() {
                try {
                    OutputStream o = socket.getOutputStream();
                    while (!closed) o.write((out.take() + "\n").getBytes(UTF8));
                } catch (Exception e) { drop(Peer.this); }
            }});
            thread(new Runnable() { @Override public void run() {
                try {
                    Reader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF8));
                    StringBuilder line = new StringBuilder();
                    int c;
                    while ((c = in.read()) >= 0) {
                        if (c == '\n') {
                            if (inbox.size() < 1000) inbox.add(new Message(id, line.toString()));
                            line.setLength(0);
                        } else if (line.length() < MAX_LINE) line.append((char) c);
                        else break; // linea demasiado larga: se expulsa
                    }
                } catch (IOException e) {
                    // conexion cerrada
                }
                drop(Peer.this);
            }});
        }
    }

    private final Map<Integer, Peer> peers = new ConcurrentHashMap<Integer, Peer>();
    private final ConcurrentLinkedQueue<Message> inbox = new ConcurrentLinkedQueue<Message>();
    private volatile boolean closed;
    private ServerSocket server;
    private DatagramSocket beacon;
    private int nextId = 1;
    public final boolean hosting;
    public volatile boolean connected, failed;

    private Net(boolean hosting) { this.hosting = hosting; }

    private static Thread thread(Runnable r) {
        Thread t = new Thread(r);
        t.setDaemon(true);
        t.start();
        return t;
    }

    public static Net host() {
        final Net n = new Net(true);
        try {
            n.server = new ServerSocket();
            n.server.setReuseAddress(true);
            n.server.bind(new InetSocketAddress(PORT));
            n.connected = true;
        } catch (IOException e) {
            n.failed = true;
            return n;
        }
        thread(new Runnable() { @Override public void run() {
            while (!n.closed) {
                try {
                    Socket s = n.server.accept();
                    if (n.peers.size() >= MAX_PEERS) { s.close(); continue; }
                    s.setTcpNoDelay(true);
                    Peer p = n.new Peer(n.nextId++, s);
                    n.peers.put(p.id, p);
                    n.inbox.add(new Message(p.id, "HELLO"));
                    p.start();
                } catch (IOException e) {
                    if (n.closed) return;
                }
            }
        }});
        thread(new Runnable() { @Override public void run() {
            try {
                n.beacon = new DatagramSocket(null);
                n.beacon.setReuseAddress(true);
                n.beacon.bind(new InetSocketAddress(DISCOVERY));
                byte[] buf = new byte[64];
                while (!n.closed) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    n.beacon.receive(p);
                    if (new String(p.getData(), 0, p.getLength(), UTF8).equals(ASK)) {
                        byte[] a = ANSWER.getBytes(UTF8);
                        n.beacon.send(new DatagramPacket(a, a.length, p.getSocketAddress()));
                    }
                }
            } catch (IOException e) {
                // sin descubrimiento o sala cerrada
            }
        }});
        return n;
    }

    /** Busca un anfitrion en la red (address null) y se conecta. No bloquea. */
    public static Net join(final String address) {
        final Net n = new Net(false);
        thread(new Runnable() { @Override public void run() {
            try {
                InetAddress host = address != null ? InetAddress.getByName(address) : discover();
                Socket s = new Socket();
                s.connect(new InetSocketAddress(host, PORT), 3000);
                s.setTcpNoDelay(true);
                if (n.closed) { s.close(); return; }
                Peer p = n.new Peer(0, s);
                n.peers.put(0, p);
                n.connected = true;
                p.start();
            } catch (IOException e) {
                n.failed = true;
            }
        }});
        return n;
    }

    private static InetAddress discover() throws IOException {
        DatagramSocket s = new DatagramSocket();
        try {
            s.setBroadcast(true);
            s.setSoTimeout(700);
            List<InetAddress> targets = new ArrayList<InetAddress>();
            targets.add(InetAddress.getByName("255.255.255.255"));
            for (NetworkInterface i : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InterfaceAddress a : i.getInterfaceAddresses())
                    if (a.getBroadcast() != null) targets.add(a.getBroadcast());
            byte[] ask = ASK.getBytes(UTF8), buf = new byte[64];
            for (int attempt = 0; attempt < 5; attempt++) {
                for (InetAddress t : targets)
                    try { s.send(new DatagramPacket(ask, ask.length, t, DISCOVERY)); } catch (IOException ignored) { }
                try {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    s.receive(p);
                    if (new String(p.getData(), 0, p.getLength(), UTF8).equals(ANSWER)) return p.getAddress();
                } catch (SocketTimeoutException e) {
                    // otro intento
                }
            }
            throw new IOException("no hay salas");
        } finally {
            s.close();
        }
    }

    public int peerCount() { return peers.size(); }
    public Set<Integer> peerIds() { return peers.keySet(); }
    public Message poll() { return inbox.poll(); }

    public void send(String line) { for (Peer p : peers.values()) p.out.offer(line); }
    public void sendTo(int id, String line) {
        Peer p = peers.get(id);
        if (p != null) p.out.offer(line);
    }

    private void drop(Peer p) {
        if (peers.remove(p.id) == null) return;
        try { p.socket.close(); } catch (IOException ignored) { }
        if (p.writer != null) p.writer.interrupt();
        if (!closed) inbox.add(new Message(p.id, null));
    }

    public void close() {
        closed = true;
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        if (beacon != null) beacon.close();
        for (Peer p : new ArrayList<Peer>(peers.values())) drop(p);
    }
}

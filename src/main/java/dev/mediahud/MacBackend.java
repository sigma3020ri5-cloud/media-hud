package dev.mediahud;

import java.nio.file.*;
import java.util.Base64;

/** macOS: needs `brew install nowplaying-cli`. Handles Spotify, Music, browsers. */
public final class MacBackend implements MediaBackend {
    private volatile MediaInfo current;
    private volatile boolean running;
    private String lastKey = "", artPath = "";
    private Path dir;
    private int n;
    private boolean warned;

    @Override public void start() {
        running = true;
        Thread t = new Thread(() -> {
            try { dir = Files.createTempDirectory("mediahud"); } catch (Exception ignored) { }
            while (running) {
                try { poll(); } catch (Exception e) {
                    if (!warned) { warned = true; MediaHudClient.LOG.warn("nowplaying-cli not available: {}", e.toString()); }
                    current = null;
                }
                try { Thread.sleep(1000); } catch (InterruptedException ignored) { }
            }
        }, "MediaHud-Mac");
        t.setDaemon(true);
        t.start();
    }

    private void poll() throws Exception {
        String[] l = LinuxBackend.run("nowplaying-cli", "get", "title", "artist", "album",
                "duration", "elapsedTime", "playbackRate").split("\n");
        if (l.length < 6 || l[0].equals("null") || l[0].isBlank()) { current = null; return; }
        String key = l[0] + "|" + l[1];
        if (!key.equals(lastKey)) {
            lastKey = key; artPath = "";
            try {
                String b64 = LinuxBackend.run("nowplaying-cli", "get", "artworkData").trim();
                if (!b64.isEmpty() && !b64.equals("null") && dir != null) {
                    Path f = dir.resolve("art_" + (++n) + ".bin");
                    Files.write(f, Base64.getDecoder().decode(b64));
                    artPath = f.toString();
                }
            } catch (Exception ignored) { }
        }
        double rate = d(l[5]);
        current = new MediaInfo("mac", l[0], nz(l[1]), nz(l[2]), rate > 0,
                (long) (d(l[4]) * 1000), (long) (d(l[3]) * 1000), artPath, System.currentTimeMillis());
    }

    private static String nz(String s) { return s.equals("null") ? "" : s; }
    private static double d(String s) { try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; } }

    @Override public MediaInfo current() { return current; }

    @Override public void send(MediaCommand c) {
        String verb = switch (c) { case PLAY_PAUSE -> "togglePlayPause"; case NEXT -> "next"; case PREVIOUS -> "previous"; };
        Thread.startVirtualThread(() -> { try { LinuxBackend.run("nowplaying-cli", verb); } catch (Exception ignored) { } });
    }

    @Override public void stop() { running = false; }
}

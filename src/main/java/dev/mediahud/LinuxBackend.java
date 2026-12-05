package dev.mediahud;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Uses MPRIS through `playerctl` (install it: sudo apt install playerctl). Works with browsers. */
public final class LinuxBackend implements MediaBackend {
    private volatile MediaInfo current;
    private volatile String player;
    private volatile boolean running;
    private boolean warned;

    @Override public void start() {
        running = true;
        Thread t = new Thread(() -> {
            while (running) {
                try { poll(); } catch (Exception e) {
                    if (!warned) { warned = true; MediaHudClient.LOG.warn("playerctl not available: {}", e.toString()); }
                    current = null;
                }
                try { Thread.sleep(1000); } catch (InterruptedException ignored) { }
            }
        }, "MediaHud-Linux");
        t.setDaemon(true);
        t.start();
    }

    private void poll() throws Exception {
        String best = null, bestStatus = "";
        for (String p : run("playerctl", "-l").split("\n")) {
            p = p.trim();
            if (p.isEmpty()) continue;
            String st = run("playerctl", "-p", p, "status").trim();
            if (best == null || (st.equals("Playing") && !bestStatus.equals("Playing"))) { best = p; bestStatus = st; }
        }
        if (best == null) { current = null; return; }
        player = best;
        String out = run("playerctl", "-p", best, "metadata", "--format",
                "{{title}}\t{{artist}}\t{{album}}\t{{mpris:artUrl}}\t{{mpris:length}}\t{{position}}");
        String[] f = out.replace("\n", "").split("\t", -1);
        if (f.length < 6 || f[0].isBlank()) { current = null; return; }
        current = new MediaInfo(best, f[0], f[1], f[2], bestStatus.equals("Playing"),
                num(f[5]) / 1000, num(f[4]) / 1000, f[3], System.currentTimeMillis());
    }

    private static long num(String s) { try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0; } }

    static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(false)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String s;
        try (InputStream in = p.getInputStream()) { s = new String(in.readAllBytes(), StandardCharsets.UTF_8); }
        p.waitFor(2, TimeUnit.SECONDS);
        return s;
    }

    @Override public MediaInfo current() { return current; }

    @Override public void send(MediaCommand c) {
        String p = player;
        if (p == null) return;
        String verb = switch (c) { case PLAY_PAUSE -> "play-pause"; case NEXT -> "next"; case PREVIOUS -> "previous"; };
        Thread.startVirtualThread(() -> { try { run("playerctl", "-p", p, verb); } catch (Exception ignored) { } });
    }

    @Override public void stop() { running = false; }
}

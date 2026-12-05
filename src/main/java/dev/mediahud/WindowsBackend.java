package dev.mediahud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;
import java.util.stream.Stream;

/** Uses the Windows System Media Transport Controls: sees Spotify, Chrome, Edge, Firefox, VLC, etc. */
public final class WindowsBackend implements MediaBackend {
    private volatile MediaInfo current;
    private Process proc;
    private Path dir, cmdFile;

    @Override public void start() {
        try {
            dir = Files.createTempDirectory("mediahud");
            Path script = dir.resolve("mediahud.ps1");
            try (InputStream in = WindowsBackend.class.getResourceAsStream("/mediahud.ps1")) {
                Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
            }
            cmdFile = dir.resolve("cmd.txt");
            proc = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-File", script.toString(), cmdFile.toString(), dir.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            Thread t = new Thread(this::readLoop, "MediaHud-Windows");
            t.setDaemon(true);
            t.start();
        } catch (Exception e) {
            MediaHudClient.LOG.error("Could not start Windows media helper", e);
        }
    }

    private void readLoop() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                try {
                    JsonObject o = JsonParser.parseString(line).getAsJsonObject();
                    if (o.has("none")) { current = null; continue; }
                    current = new MediaInfo(
                            str(o, "app"), str(o, "title"), str(o, "artist"), str(o, "album"),
                            o.get("playing").getAsBoolean(), o.get("pos").getAsLong(), o.get("dur").getAsLong(),
                            str(o, "art"), System.currentTimeMillis());
                } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    @Override public MediaInfo current() { return current; }

    @Override public void send(MediaCommand c) {
        try { if (cmdFile != null) Files.writeString(cmdFile, c.name()); } catch (Exception ignored) { }
    }

    @Override public void stop() {
        if (proc != null) proc.destroy();
        if (dir != null) try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (Exception ignored) { }
    }
}

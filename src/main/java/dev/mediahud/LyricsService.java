package dev.mediahud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Time-synced lyrics from LRCLIB (free, no API key). */
public final class LyricsService {
    private record Line(long ms, String text) { }

    private static final Pattern LRC = Pattern.compile("^\\[(\\d+):(\\d+(?:\\.\\d+)?)](.*)$");
    private static final Pattern BROWSER = Pattern.compile("(?i)chrome|firefox|edge|brave|opera|vivaldi|zen|browser|arc");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private volatile List<Line> lines = List.of();
    private volatile String status = "";
    private volatile String forKey = "";

    public void request(MediaInfo m) {
        String key = m.trackKey() + (m.durMs() / 1000);
        if (key.equals(forKey)) return;
        forKey = key;
        lines = List.of();
        status = "Loading lyrics...";
        Thread.startVirtualThread(() -> fetch(m, key));
    }

    /** {current line, next line}; either may be empty. */
    public String[] at(long posMs) {
        List<Line> l = lines;
        if (l.isEmpty()) return new String[]{status, ""};
        int idx = -1;
        for (int i = 0; i < l.size(); i++) { if (l.get(i).ms() <= posMs) idx = i; else break; }
        String cur = idx >= 0 ? l.get(idx).text() : "";
        String next = idx + 1 < l.size() ? l.get(idx + 1).text() : "";
        return new String[]{cur, next};
    }

    private void fetch(MediaInfo m, String key) {
        try {
            String[] ta = clean(m.title(), m.artist(), m.app());
            String q = "track_name=" + enc(ta[0]) + "&artist_name=" + enc(ta[1])
                    + (m.album().isBlank() ? "" : "&album_name=" + enc(m.album()))
                    + (m.durMs() > 0 ? "&duration=" + (m.durMs() / 1000) : "");
            String body = get("https://lrclib.net/api/get?" + q);
            String synced = null;
            if (body != null) synced = field(JsonParser.parseString(body).getAsJsonObject(), "syncedLyrics");
            if (synced == null) {
                String sb = get("https://lrclib.net/api/search?q=" + enc(ta[1] + " " + ta[0]));
                if (sb != null) {
                    JsonArray arr = JsonParser.parseString(sb).getAsJsonArray();
                    for (JsonElement e : arr) {
                        String s = field(e.getAsJsonObject(), "syncedLyrics");
                        if (s != null) { synced = s; break; }
                    }
                }
            }
            if (!key.equals(forKey)) return;
            if (synced == null) { status = "No synced lyrics found"; return; }
            List<Line> out = new ArrayList<>();
            for (String raw : synced.split("\n")) {
                Matcher mt = LRC.matcher(raw.trim());
                if (!mt.matches()) continue;
                long ms = (long) ((Integer.parseInt(mt.group(1)) * 60 + Double.parseDouble(mt.group(2))) * 1000);
                out.add(new Line(ms, mt.group(3).trim()));
            }
            lines = out;
            status = out.isEmpty() ? "No synced lyrics found" : "";
        } catch (Exception e) {
            if (key.equals(forKey)) status = "Lyrics unavailable";
        }
    }

    private String get(String url) throws Exception {
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "MediaHud/1.0 (Minecraft Fabric mod)")
                .timeout(Duration.ofSeconds(8)).build(), HttpResponse.BodyHandlers.ofString());
        return r.statusCode() == 200 ? r.body() : null;
    }

    private static String field(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() && !o.get(k).getAsString().isBlank() ? o.get(k).getAsString() : null;
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    /** Browser tabs (e.g. YouTube) usually report "Artist - Song (Official Video)" as the title. */
    static String[] clean(String title, String artist, String app) {
        artist = artist.replaceAll("(?i) - topic$", "").replaceAll("(?i)vevo$", "").trim();
        title = title.replaceAll("(?i)[(\\[][^)\\]]*(official|lyrics?|audio|video|visuali[sz]er|remaster|hd|4k)[^)\\]]*[)\\]]", "").trim();
        int dash = title.indexOf(" - ");
        if (dash > 0 && (artist.isEmpty() || title.toLowerCase().startsWith(artist.toLowerCase())
                || BROWSER.matcher(app).find())) {
            artist = title.substring(0, dash).trim();
            title = title.substring(dash + 3).trim();
        }
        return new String[]{title, artist};
    }
}

package dev.mediahud;

public record MediaInfo(String app, String title, String artist, String album,
                        boolean playing, long posMs, long durMs, String artSrc, long receivedAt) {

    /** Position extrapolated between backend polls so the progress bar moves smoothly. */
    public long livePos() {
        if (!playing) return posMs;
        long p = posMs + (System.currentTimeMillis() - receivedAt);
        return durMs > 0 ? Math.min(p, durMs) : p;
    }

    public String trackKey() { return app + "\0" + title + "\0" + artist + "\0" + album; }
}

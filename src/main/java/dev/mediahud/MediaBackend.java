package dev.mediahud;

public interface MediaBackend {
    void start();
    void stop();
    /** Latest media state, or null if nothing is playing / no player found. */
    MediaInfo current();
    void send(MediaCommand command);

    static MediaBackend create() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) return new WindowsBackend();
        if (os.contains("mac")) return new MacBackend();
        return new LinuxBackend();
    }
}

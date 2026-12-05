package dev.mediahud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;

/** Compact card: art, title, artist, thin progress bar, one lyric line. Key hints show while chat is open. */
public final class MediaHud {
    public static boolean showHud = true;
    public static boolean showLyrics = true;

    private static final ArtTexture ART = new ArtTexture();
    private static final LyricsService LYRICS = new LyricsService();

    private static final int X = 6, Y = 6, W = 190, H = 44, ART_SIZE = 36;
    private static final int BG = 0xB0101014, WHITE = 0xFFFFFFFF, GREY = 0xFFA0A0A8, GREEN = 0xFF1DB954;

    private MediaHud() { }

    // If Mojang renames a draw call, fix it here only.
    private static void rect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) { g.fill(x1, y1, x2, y2, c); }
    private static void text(GuiGraphicsExtractor g, Font f, String s, int x, int y, int c) { g.text(f, s, x, y, c, true); }
    private static void image(GuiGraphicsExtractor g, int x, int y, int s) {
        g.blit(RenderPipelines.GUI_TEXTURED, ArtTexture.ID, x, y, 0f, 0f, s, s, s, s);
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (!showHud || mc.options.hideGui) return;
        MediaInfo m = MediaHudClient.backend.current();
        if (m == null) return;
        Font f = mc.font;

        ART.request(m.artSrc());
        if (showLyrics) LYRICS.request(m);

        // card
        rect(g, X, Y, X + W, Y + H, BG);
        if (ART.ready()) image(g, X + 4, Y + 4, ART_SIZE);
        else rect(g, X + 4, Y + 4, X + 4 + ART_SIZE, Y + 4 + ART_SIZE, 0xFF303038);

        int tx = X + ART_SIZE + 10, tw = W - ART_SIZE - 16;
        String title = (m.playing() ? "" : "|| ") + m.title();
        text(g, f, scroll(f, title, tw), tx, Y + 9, WHITE);
        text(g, f, scroll(f, m.artist().isBlank() ? m.album() : m.artist(), tw), tx, Y + 21, GREY);

        // progress bar along the bottom edge
        long pos = m.livePos();
        rect(g, X, Y + H - 2, X + W, Y + H, 0xFF383840);
        if (m.durMs() > 0)
            rect(g, X, Y + H - 2, X + (int) (W * Math.min(1.0, (double) pos / m.durMs())), Y + H, GREEN);

        int below = Y + H + 3;

        // one lyric line
        if (showLyrics) {
            String line = LYRICS.at(pos)[0];
            if (!line.isBlank()) {
                int lw = Math.min(W, f.width(line) + 10);
                rect(g, X, below, X + lw, below + 14, BG);
                text(g, f, f.plainSubstrByWidth(line, W - 10), X + 5, below + 3, WHITE);
                below += 17;
            }
        }

        // key hints only while chat is open
        if (mc.screen instanceof ChatScreen) {
            String hint = k(MediaHudClientKeys.PREV) + " prev   " + k(MediaHudClientKeys.PLAY) + " play/pause   "
                    + k(MediaHudClientKeys.NEXT) + " next";
            text(g, f, hint, X, below + 2, GREY);
        }
    }

    /** Long text scrolls like a marquee; short text stays put. */
    private static String scroll(Font f, String s, int w) {
        if (f.width(s) <= w) return s;
        String loop = s + "   " + s;
        int off = (int) ((System.currentTimeMillis() / 180) % (s.length() + 3));
        return f.plainSubstrByWidth(loop.substring(off), w);
    }

    private static String k(net.minecraft.client.KeyMapping key) { return key.getTranslatedKeyMessage().getString(); }
}

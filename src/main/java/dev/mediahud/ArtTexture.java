package dev.mediahud;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/** Loads album art (file path or http URL) into a GPU texture off-thread. */
public final class ArtTexture {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("mediahud", "album_art");
    private static final int SIZE = 128;

    private String loadedSrc = "";
    private volatile String requested = "";
    private boolean registered;

    public boolean ready() { return registered; }

    public void request(String src) {
        if (src == null) src = "";
        if (Objects.equals(src, loadedSrc) || Objects.equals(src, requested)) return;
        requested = src;
        final String s = src;
        if (s.isEmpty()) { Minecraft.getInstance().execute(() -> { release(); loadedSrc = s; }); return; }
        CompletableFuture.runAsync(() -> {
            NativeImage img = null;
            try {
                BufferedImage bi = ImageIO.read(new ByteArrayInputStream(read(s)));
                if (bi != null) img = scale(bi);
            } catch (Exception e) {
                MediaHudClient.LOG.debug("Album art load failed: {}", e.toString());
            }
            final NativeImage fin = img;
            Minecraft.getInstance().execute(() -> {
                if (!s.equals(requested)) { if (fin != null) fin.close(); return; }
                release();
                if (fin != null) {
                    Minecraft.getInstance().getTextureManager()
                            .register(ID, new DynamicTexture(() -> "mediahud album art", fin));
                    registered = true;
                }
                loadedSrc = s;
            });
        });
    }

    private void release() {
        if (registered) { Minecraft.getInstance().getTextureManager().release(ID); registered = false; }
    }

    private static byte[] read(String src) throws Exception {
        if (src.startsWith("http://") || src.startsWith("https://")) {
            var c = URI.create(src).toURL().openConnection();
            c.setRequestProperty("User-Agent", "MediaHud/1.0");
            c.setConnectTimeout(5000); c.setReadTimeout(5000);
            try (var in = c.getInputStream()) { return in.readAllBytes(); }
        }
        Path p = src.startsWith("file:") ? Path.of(URI.create(src)) : Path.of(src);
        return Files.readAllBytes(p);
    }

    private static NativeImage scale(BufferedImage bi) {
        BufferedImage sq = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sq.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int w = bi.getWidth(), h = bi.getHeight(), side = Math.min(w, h);
        g.drawImage(bi, 0, 0, SIZE, SIZE, (w - side) / 2, (h - side) / 2, (w + side) / 2, (h + side) / 2, null);
        g.dispose();
        NativeImage out = new NativeImage(SIZE, SIZE, false);
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) out.setPixel(x, y, sq.getRGB(x, y)); // ARGB
        return out;
    }
}

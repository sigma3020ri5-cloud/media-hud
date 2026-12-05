package dev.mediahud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MediaHudClient implements ClientModInitializer {
    public static final String ID = "mediahud";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    public static MediaBackend backend;
    public static KeyMapping PLAY, PREV, NEXT, LYRICS, HUD;

    @Override public void onInitializeClient() {
        backend = MediaBackend.create();
        backend.start();
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> backend.stop());

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        PLAY   = key("play_pause",    GLFW.GLFW_KEY_BACKSLASH,     cat);
        PREV   = key("previous",      GLFW.GLFW_KEY_LEFT_BRACKET,  cat);
        NEXT   = key("next",          GLFW.GLFW_KEY_RIGHT_BRACKET, cat);
        MediaHudClientKeys.PLAY = PLAY; MediaHudClientKeys.PREV = PREV; MediaHudClientKeys.NEXT = NEXT;
        LYRICS = key("toggle_lyrics", GLFW.GLFW_KEY_SEMICOLON,     cat);
        HUD    = key("toggle_hud",    GLFW.GLFW_KEY_APOSTROPHE,    cat);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (PLAY.consumeClick())   backend.send(MediaCommand.PLAY_PAUSE);
            while (PREV.consumeClick())   backend.send(MediaCommand.PREVIOUS);
            while (NEXT.consumeClick())   backend.send(MediaCommand.NEXT);
            while (LYRICS.consumeClick()) MediaHud.showLyrics = !MediaHud.showLyrics;
            while (HUD.consumeClick())    MediaHud.showHud = !MediaHud.showHud;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "hud"), MediaHud::render);
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key." + ID + "." + name, InputConstants.Type.KEYSYM, code, cat));
    }
}

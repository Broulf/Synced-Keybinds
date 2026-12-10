package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class VersionAccess {
    private static final Method GUI_SCREEN = RuntimeMembers.method(Gui.class, "screen");
    private static final Method VIDEO_MODES = RuntimeMembers.method(Monitor.class, "videoModes");
    private static final Method REFRESH_RATE = RuntimeMembers.method(VideoMode.class, "getRefreshRate");
    private static final Method SDL_KEY_DOWN = RuntimeMembers.method(InputConstants.class, "isKeyDown", int.class);
    private static final Map<String, Optional<Method>> OPTIONS = new ConcurrentHashMap<>();

    private VersionAccess() {}

    public static Screen screen(Minecraft minecraft) {
        if (GUI_SCREEN == null) {
            return minecraft.screen;
        }
        return minecraft.gui == null ? null : (Screen) RuntimeMembers.invoke(GUI_SCREEN, minecraft.gui);
    }

    public static boolean isKeyDown(int code) {
        return SDL_KEY_DOWN == null ? InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), code)
                : (boolean) RuntimeMembers.invoke(SDL_KEY_DOWN, null, code);
    }

    static String categoryKey(KeyMapping mapping) {
        var label = mapping.getCategory().label();
        return label.getContents() instanceof TranslatableContents translated ? translated.getKey() : label.getString();
    }

    static OptionInstance<?> videoOption(Options options, String id) {
        Optional<Method> getter = OPTIONS.computeIfAbsent(id,
                name -> Optional.ofNullable(RuntimeMembers.method(Options.class, name)));
        return getter.isEmpty() ? null : (OptionInstance<?>) RuntimeMembers.invoke(getter.get(), options);
    }

    static void reloadGraphicsMode(Minecraft minecraft) {
        // The 26.x graphics preset applies and reloads its own renderer settings.
    }

    static String writeMode(VideoMode mode) {
        if (REFRESH_RATE.getReturnType() == int.class) {
            return mode.write();
        }
        float hz = (float) RuntimeMembers.invoke(REFRESH_RATE, mode);
        String refresh = hz == (int) hz ? Integer.toString((int) hz) : Float.toString(hz);
        int bits = mode.getRedBits() + mode.getGreenBits() + mode.getBlueBits();
        return mode.getWidth() + "x" + mode.getHeight() + "@" + refresh + ":" + bits;
    }

    static Optional<VideoMode> supportedMode(Monitor monitor, String mode) {
        if (VIDEO_MODES == null) {
            return VideoMode.read(mode).filter(candidate -> monitor.getVideoModeIndex(candidate) >= 0);
        }
        @SuppressWarnings("unchecked")
        List<VideoMode> modes = (List<VideoMode>) RuntimeMembers.invoke(VIDEO_MODES, monitor);
        return modes.stream().filter(candidate -> writeMode(candidate).equals(mode)).findFirst();
    }

    static KeybindProfile.Assignment encodeKey(InputConstants.Key key, KeyModifier modifier) {
        return SDL_KEY_DOWN == null ? LegacyAssignments.encode(key, modifier) : SdlAssignments.encode(key, modifier);
    }

    static InputConstants.Key decodeKey(KeybindProfile.Assignment assignment) {
        return SDL_KEY_DOWN == null ? LegacyAssignments.decode(assignment) : SdlAssignments.decode(assignment);
    }
}

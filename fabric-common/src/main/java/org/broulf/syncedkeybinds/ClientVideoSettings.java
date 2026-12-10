package org.broulf.syncedkeybinds;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

final class ClientVideoSettings {
    private static final String FULLSCREEN_RESOLUTION = "fullscreenResolution";

    private final Minecraft minecraft;
    private final List<Setting<?>> settings;
    private final Setting<?> graphicsMode;
    private final Setting<?> graphicsPreset;
    private final Setting<?> improvedTransparency;
    private JsonElement lastRequestedPreset;

    ClientVideoSettings(Minecraft minecraft) {
        this.minecraft = minecraft;
        graphicsMode = setting("graphicsMode");
        graphicsPreset = setting("graphicsPreset");
        improvedTransparency = setting("improvedTransparency");
        settings = new ArrayList<>();
        for (String id : List.of(
                "fov",
                "biomeBlendRadius",
                "renderDistance",
                "prioritizeChunkUpdates",
                "simulationDistance",
                "ambientOcclusion",
                "framerateLimit",
                "enableVsync",
                "bobView",
                "attackIndicator",
                "gamma",
                "cloudStatus",
                "particles",
                "mipmapLevels",
                "entityShadows",
                "screenEffectScale",
                "entityDistanceScaling",
                "fovEffectScale",
                "showAutosaveIndicator",
                "glintSpeed",
                "glintStrength",
                "menuBackgroundBlurriness",
                "cloudRange",
                "cutoutLeaves",
                "textureFiltering",
                "maxAnisotropyBit",
                "weatherRadius",
                "inactivityFpsLimit",
                "exclusiveFullscreen",
                "vignette",
                "chunkSectionFadeInTime",
                "fullscreen",
                "guiScale"
        )) {
            Setting<?> setting = setting(id);
            if (setting != null) {
                settings.add(setting);
            }
        }
    }

    private Setting<?> setting(String id) {
        OptionInstance<?> option = VersionAccess.videoOption(minecraft.options, id);
        if (option == null) {
            return null;
        }
        if (id.equals("fov")) {
            // Minecraft stores FOV as a normalized double. The shared profile stores degrees.
            @SuppressWarnings("unchecked")
            OptionInstance<Integer> fov = (OptionInstance<Integer>) option;
            return new Setting<>(id, fov, Codec.INT);
        }
        return new Setting<>(id, option);
    }

    static boolean isEditing(Screen screen) {
        return screen instanceof OptionsScreen
                || screen instanceof VideoSettingsScreen
                || screen instanceof UnsupportedGraphicsWarningScreen
                || screen instanceof AccessibilityOptionsScreen;
    }

    Map<String, JsonElement> snapshot() {
        Map<String, JsonElement> values = new LinkedHashMap<>();
        capture(graphicsMode, values);
        capture(graphicsPreset, values);
        capture(improvedTransparency, values);
        settings.forEach(setting -> setting.capture(values));
        values.put(FULLSCREEN_RESOLUTION, new JsonPrimitive(
                minecraft.getWindow().getPreferredFullscreenVideoMode().map(VersionAccess::writeMode).orElse("")));
        return values;
    }

    private static void capture(Setting<?> setting, Map<String, JsonElement> values) {
        if (setting != null) {
            setting.capture(values);
        }
    }

    boolean apply(Map<String, JsonElement> values) {
        int oldMipmaps = minecraft.options.mipmapLevels().get();
        Object oldAnisotropy = currentValue("maxAnisotropyBit");
        Object oldFiltering = currentValue("textureFiltering");
        boolean gpuWarnlisted = (graphicsMode != null || graphicsPreset != null || improvedTransparency != null)
                && minecraft.getGpuWarnlistManager().hasWarnings();
        boolean changed = applyFullscreenResolution(values.get(FULLSCREEN_RESOLUTION));
        if (graphicsMode != null && graphicsMode.apply(values, value -> allowedGraphics(value, gpuWarnlisted))) {
            VersionAccess.reloadGraphicsMode(minecraft);
            changed = true;
        }
        JsonElement requestedPreset = values.get("graphicsPreset");
        // A preset sets multiple options. An individual override may then switch it to Custom.
        if (graphicsPreset != null && requestedPreset != null && !requestedPreset.equals(lastRequestedPreset)) {
            changed |= graphicsPreset.apply(values, value -> allowedGraphics(value, gpuWarnlisted));
            lastRequestedPreset = requestedPreset;
        }
        for (Setting<?> setting : settings) {
            changed |= setting.apply(values);
        }
        if (improvedTransparency != null) {
            changed |= improvedTransparency.apply(values, value -> !Boolean.TRUE.equals(value) || !gpuWarnlisted);
        }
        int mipmaps = minecraft.options.mipmapLevels().get();
        if (oldMipmaps != mipmaps
                || !Objects.equals(oldAnisotropy, currentValue("maxAnisotropyBit"))
                || !Objects.equals(oldFiltering, currentValue("textureFiltering"))) {
            minecraft.updateMaxMipLevel(mipmaps);
            minecraft.delayTextureReload();
        }
        return changed;
    }

    private Object currentValue(String id) {
        OptionInstance<?> setting = VersionAccess.videoOption(minecraft.options, id);
        return setting == null ? null : setting.get();
    }

    private static boolean allowedGraphics(Object value, boolean gpuWarnlisted) {
        return !gpuWarnlisted || !(value instanceof Enum<?> mode && mode.name().equals("FABULOUS"));
    }

    private boolean applyFullscreenResolution(JsonElement value) {
        if (!(value instanceof JsonPrimitive resolution) || !resolution.isString()) {
            return false;
        }
        Window window = minecraft.getWindow();
        String mode = resolution.getAsString();
        Optional<VideoMode> desired = Optional.empty();
        if (!mode.isEmpty()) {
            var monitor = window.findBestMonitor();
            if (monitor == null) {
                return false;
            }
            desired = VersionAccess.supportedMode(monitor, mode);
            if (desired.isEmpty()) {
                return false;
            }
        }
        if (desired.equals(window.getPreferredFullscreenVideoMode())) {
            return false;
        }
        window.setPreferredFullscreenVideoMode(desired);
        window.changeFullscreenVideoMode();
        return true;
    }

    private record Setting<T>(String id, OptionInstance<T> option, Codec<T> codec) {
        Setting(String id, OptionInstance<T> option) {
            this(id, option, option.codec());
        }

        void capture(Map<String, JsonElement> values) {
            codec.encodeStart(JsonOps.INSTANCE, option.get()).result().ifPresent(value -> values.put(id, value));
        }

        boolean apply(Map<String, JsonElement> values) {
            return apply(values, value -> true);
        }

        boolean apply(Map<String, JsonElement> values, Predicate<T> allowed) {
            JsonElement saved = values.get(id);
            if (saved == null) {
                return false;
            }
            Optional<T> desired = codec.parse(JsonOps.INSTANCE, saved).result()
                    .flatMap(option.values()::validateValue);
            if (desired.isEmpty() || desired.get().equals(option.get()) || !allowed.test(desired.get())) {
                return false;
            }
            option.set(desired.get());
            return true;
        }
    }
}

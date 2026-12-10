package org.broulf.syncedkeybinds;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

final class ClientVideoSettings {
    private static final String FULLSCREEN_RESOLUTION = "fullscreenResolution";

    private final Minecraft minecraft;
    private final List<Setting<?>> settings;
    private final Setting<GraphicsPreset> graphicsPreset;
    private final Setting<Boolean> improvedTransparency;
    private JsonElement lastRequestedPreset;

    ClientVideoSettings(Minecraft minecraft) {
        this.minecraft = minecraft;
        Options options = minecraft.options;
        graphicsPreset = new Setting<>("graphicsPreset", options.graphicsPreset());
        improvedTransparency = new Setting<>("improvedTransparency", options.improvedTransparency());
        settings = List.of(
                new Setting<>("fov", options.fov(), Codec.INT),
                new Setting<>("biomeBlendRadius", options.biomeBlendRadius()),
                new Setting<>("renderDistance", options.renderDistance()),
                new Setting<>("prioritizeChunkUpdates", options.prioritizeChunkUpdates()),
                new Setting<>("simulationDistance", options.simulationDistance()),
                new Setting<>("ambientOcclusion", options.ambientOcclusion()),
                new Setting<>("framerateLimit", options.framerateLimit()),
                new Setting<>("enableVsync", options.enableVsync()),
                new Setting<>("bobView", options.bobView()),
                new Setting<>("attackIndicator", options.attackIndicator()),
                new Setting<>("gamma", options.gamma()),
                new Setting<>("cloudStatus", options.cloudStatus()),
                new Setting<>("particles", options.particles()),
                new Setting<>("mipmapLevels", options.mipmapLevels()),
                new Setting<>("entityShadows", options.entityShadows()),
                new Setting<>("screenEffectScale", options.screenEffectScale()),
                new Setting<>("entityDistanceScaling", options.entityDistanceScaling()),
                new Setting<>("fovEffectScale", options.fovEffectScale()),
                new Setting<>("showAutosaveIndicator", options.showAutosaveIndicator()),
                new Setting<>("glintSpeed", options.glintSpeed()),
                new Setting<>("glintStrength", options.glintStrength()),
                new Setting<>("menuBackgroundBlurriness", options.menuBackgroundBlurriness()),
                new Setting<>("cloudRange", options.cloudRange()),
                new Setting<>("cutoutLeaves", options.cutoutLeaves()),
                new Setting<>("textureFiltering", options.textureFiltering()),
                new Setting<>("maxAnisotropyBit", options.maxAnisotropyBit()),
                new Setting<>("weatherRadius", options.weatherRadius()),
                new Setting<>("inactivityFpsLimit", options.inactivityFpsLimit()),
                new Setting<>("exclusiveFullscreen", options.exclusiveFullscreen()),
                new Setting<>("vignette", options.vignette()),
                new Setting<>("chunkSectionFadeInTime", options.chunkSectionFadeInTime()),
                new Setting<>("fullscreen", options.fullscreen()),
                new Setting<>("guiScale", options.guiScale())
        );
    }

    static boolean isEditing(Screen screen) {
        return screen instanceof OptionsScreen
                || screen instanceof VideoSettingsScreen
                || screen instanceof UnsupportedGraphicsWarningScreen
                || screen instanceof AccessibilityOptionsScreen;
    }

    Map<String, JsonElement> snapshot() {
        Map<String, JsonElement> values = new LinkedHashMap<>();
        graphicsPreset.capture(values);
        improvedTransparency.capture(values);
        settings.forEach(setting -> setting.capture(values));
        values.put(FULLSCREEN_RESOLUTION, new JsonPrimitive(
                minecraft.getWindow().getPreferredFullscreenVideoMode().map(VideoMode::write).orElse("")));
        return values;
    }

    boolean apply(Map<String, JsonElement> values) {
        Options options = minecraft.options;
        int oldMipmaps = options.mipmapLevels().get();
        int oldAnisotropy = options.maxAnisotropyBit().get();
        var oldFiltering = options.textureFiltering().get();
        boolean gpuWarnlisted = minecraft.getGpuWarnlistManager().hasWarnings();
        boolean changed = applyFullscreenResolution(values.get(FULLSCREEN_RESOLUTION));
        JsonElement requestedPreset = values.get(graphicsPreset.id());
        // A preset sets multiple options. An individual override may then switch it to Custom.
        if (requestedPreset != null && !requestedPreset.equals(lastRequestedPreset)) {
            changed |= graphicsPreset.apply(values, value -> value != GraphicsPreset.FABULOUS || !gpuWarnlisted);
            lastRequestedPreset = requestedPreset;
        }
        for (Setting<?> setting : settings) {
            changed |= setting.apply(values);
        }
        changed |= improvedTransparency.apply(values, value -> !value || !gpuWarnlisted);
        if (oldMipmaps != options.mipmapLevels().get()
                || oldAnisotropy != options.maxAnisotropyBit().get()
                || oldFiltering != options.textureFiltering().get()) {
            minecraft.updateMaxMipLevel(options.mipmapLevels().get());
            minecraft.delayTextureReload();
        }
        return changed;
    }

    private boolean applyFullscreenResolution(JsonElement value) {
        if (!(value instanceof JsonPrimitive resolution) || !resolution.isString()) {
            return false;
        }
        Window window = minecraft.getWindow();
        String mode = resolution.getAsString();
        Optional<VideoMode> desired = VideoMode.read(mode);
        if (!mode.isEmpty()) {
            var monitor = window.findBestMonitor();
            if (desired.isEmpty() || monitor == null || monitor.getVideoModeIndex(desired.get()) < 0) {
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

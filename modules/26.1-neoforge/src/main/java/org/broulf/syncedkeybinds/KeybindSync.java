package org.broulf.syncedkeybinds;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class KeybindSync {
    private static final int SYNC_INTERVAL_TICKS = 20;

    private int ticksUntilSync;
    private UUID playerId;
    private ProfileStore store;
    private ClientVideoSettings video;
    private Language activeLanguage;
    private Language english;
    private String languageCode;
    private Map<String, KeybindProfile.Assignment> previous = Map.of();
    private Double previousSensitivity;
    private Map<String, JsonElement> previousVideo = Map.of();
    private String lastFailure;

    void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isGameLoadFinished()
                || minecraft.screen instanceof MouseSettingsScreen
                || ClientVideoSettings.isEditing(minecraft.screen)
                || (minecraft.screen instanceof KeyBindsScreen controls && controls.selectedKey != null)) {
            ticksUntilSync = 0;
            return;
        }
        if (ticksUntilSync == 0) {
            sync(minecraft);
            ticksUntilSync = SYNC_INTERVAL_TICKS;
        }
        ticksUntilSync--;
    }

    void onShutdown(GameShuttingDownEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.isSameThread() && minecraft.isGameLoadFinished()) {
            sync(minecraft);
        }
    }

    private void sync(Minecraft minecraft) {
        UUID accountId = minecraft.getUser().getProfileId();
        if (accountId == null || (accountId.getMostSignificantBits() == 0 && accountId.getLeastSignificantBits() == 0)) {
            return;
        }
        if (!accountId.equals(playerId)) {
            store = new ProfileStore(ProfileStore.documents().resolve("Synced Keybinds"), accountId);
            video = new ClientVideoSettings(minecraft);
            playerId = accountId;
            previous = Map.of();
            previousSensitivity = null;
            previousVideo = Map.of();
        }

        if (activeLanguage != Language.getInstance()) {
            activeLanguage = Language.getInstance();
            languageCode = minecraft.getLanguageManager().getSelected();
            english = languageCode.equals("en_us")
                    ? activeLanguage : ClientLanguage.loadFrom(minecraft.getResourceManager(), List.of("en_us"), false);
        }

        Map<String, KeybindProfile.Current> current = new LinkedHashMap<>();
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            current.put(mapping.getName(), new KeybindProfile.Current(label(mapping), assignment(mapping)));
        }

        try {
            KeybindProfile.Update update = store.sync(current, previous, minecraft.options.sensitivity().get(),
                    previousSensitivity, video.snapshot(), previousVideo);
            if (update != null) {
                apply(minecraft, update);
                Map<String, KeybindProfile.Assignment> applied = new LinkedHashMap<>();
                for (KeyMapping mapping : minecraft.options.keyMappings) {
                    applied.put(mapping.getName(), assignment(mapping));
                }
                previous = applied;
                previousSensitivity = minecraft.options.sensitivity().get();
                previousVideo = video.snapshot();
                lastFailure = null;
            }
        } catch (IOException | SecurityException exception) {
            String failure = exception.toString();
            if (!Objects.equals(failure, lastFailure)) {
                SyncedKeybinds.LOGGER.warn("Could not sync the profile for {}", accountId, exception);
                lastFailure = failure;
            }
        }
    }

    private KeybindProfile.Label label(KeyMapping mapping) {
        Language translations = english;
        String code = "en_us";
        if (!english.has(mapping.getName())) {
            translations = activeLanguage;
            code = languageCode;
        }
        String action = translations.getOrDefault(mapping.getName(), "").strip();
        if (action.isEmpty()) {
            return null;
        }
        String categoryKey = mapping.getCategory().id().toLanguageKey("key.category");
        String category = translations.getOrDefault(categoryKey).strip();
        return new KeybindProfile.Label(code, category.toLowerCase(Locale.ROOT), action.toLowerCase(Locale.ROOT));
    }

    private static KeybindProfile.Assignment assignment(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        return new KeybindProfile.Assignment(key.getType(), key.getValue(), mapping.getKeyModifier());
    }

    private void apply(Minecraft minecraft, KeybindProfile.Update update) {
        boolean bindingsChanged = false;
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            KeybindProfile.Assignment desired = update.selected().get(mapping.getName());
            if (!desired.equals(assignment(mapping))) {
                mapping.setKeyModifierAndCode(desired.modifier(), desired.type().getOrCreate(desired.code()));
                bindingsChanged = true;
            }
        }
        if (bindingsChanged) {
            KeyMapping.releaseAll();
            KeyMapping.resetMapping();
            if (minecraft.screen instanceof KeyBindsScreen controls) {
                for (var child : controls.children()) {
                    if (child instanceof KeyBindsList list) {
                        list.refreshEntries();
                    }
                }
            }
        }
        var sensitivity = minecraft.options.sensitivity();
        Double desiredSensitivity = update.profile().mouseSensitivity();
        boolean sensitivityChanged = !sensitivity.get().equals(desiredSensitivity);
        if (sensitivityChanged) {
            sensitivity.set(desiredSensitivity);
        }
        boolean videoChanged = video.apply(update.profile().videoSettings());
        if (bindingsChanged || sensitivityChanged || videoChanged) {
            minecraft.options.save();
        }
    }
}

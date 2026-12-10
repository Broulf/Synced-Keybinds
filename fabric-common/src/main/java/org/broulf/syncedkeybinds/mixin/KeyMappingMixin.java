package org.broulf.syncedkeybinds.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import org.broulf.syncedkeybinds.FabricInputContext;
import org.broulf.syncedkeybinds.KeyCapture;
import org.broulf.syncedkeybinds.KeyModifier;
import org.broulf.syncedkeybinds.ModifiedKeyMapping;
import org.broulf.syncedkeybinds.VersionAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

@Mixin(KeyMapping.class)
abstract class KeyMappingMixin implements ModifiedKeyMapping {
    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow @Final private static Map<InputConstants.Key, ?> MAP;
    @Shadow private InputConstants.Key key;
    @Shadow private int clickCount;

    @Unique private static int syncedKeybinds$modifiedCount;
    @Unique private static final Set<KeyMapping> syncedKeybinds$pressed =
            Collections.newSetFromMap(new IdentityHashMap<>());
    // Some ToggleKeyMapping constructors call setKey before the instance has initialized its fields.
    @Unique private KeyModifier syncedKeybinds$modifier;

    @Override
    public InputConstants.Key syncedKeybinds$key() {
        return key;
    }

    @Override
    public KeyModifier syncedKeybinds$modifier() {
        return syncedKeybinds$modifier == null ? KeyModifier.NONE : syncedKeybinds$modifier;
    }

    @Override
    public void syncedKeybinds$setModifier(KeyModifier modifier) {
        KeyModifier old = syncedKeybinds$modifier();
        if (old == modifier) {
            return;
        }
        if (old == KeyModifier.NONE) {
            syncedKeybinds$modifiedCount++;
        } else if (modifier == KeyModifier.NONE) {
            syncedKeybinds$modifiedCount--;
        }
        syncedKeybinds$modifier = modifier;
    }

    @Inject(method = "setKey", at = @At("HEAD"), cancellable = true)
    private void syncedKeybinds$onSetKey(InputConstants.Key newKey, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        KeyModifier modifier = KeyModifier.NONE;
        if (minecraft != null && VersionAccess.screen(minecraft) instanceof KeyBindsScreen controls
                && controls.selectedKey == (Object) this) {
            if (((KeyCapture) controls).syncedKeybinds$captureModifier(newKey)) {
                ci.cancel();
                return;
            }
            if (!newKey.equals(InputConstants.UNKNOWN)) {
                modifier = KeyModifier.held();
            }
        }
        syncedKeybinds$setModifier(modifier);
    }

    @Inject(method = "getTranslatedKeyMessage", at = @At("RETURN"), cancellable = true)
    private void syncedKeybinds$displayModifier(CallbackInfoReturnable<Component> cir) {
        KeyModifier modifier = syncedKeybinds$modifier();
        if (modifier != KeyModifier.NONE) {
            cir.setReturnValue(Component.empty().append(modifier.label()).append(" + ").append(cir.getReturnValue()));
        }
    }

    @Inject(method = "isDefault", at = @At("RETURN"), cancellable = true)
    private void syncedKeybinds$checkDefault(CallbackInfoReturnable<Boolean> cir) {
        if (syncedKeybinds$modifier() != KeyModifier.NONE) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "same", at = @At("RETURN"), cancellable = true)
    private void syncedKeybinds$checkConflict(KeyMapping other, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && syncedKeybinds$modifier() != ((ModifiedKeyMapping) other).syncedKeybinds$modifier()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"matches", "matchesMouse"}, at = @At("RETURN"), cancellable = true)
    private void syncedKeybinds$matchModifier(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            List<KeyMapping> routed = syncedKeybinds$routed(key);
            if (routed != null && !routed.contains(this)) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void syncedKeybinds$click(InputConstants.Key key, CallbackInfo ci) {
        List<KeyMapping> routed = syncedKeybinds$routed(key);
        if (routed != null) {
            for (KeyMapping mapping : routed) {
                ((KeyMappingMixin) (Object) mapping).clickCount++;
            }
            ci.cancel();
        }
    }

    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private static void syncedKeybinds$set(InputConstants.Key key, boolean down, CallbackInfo ci) {
        if (!down && !syncedKeybinds$pressed.isEmpty()) {
            var iterator = syncedKeybinds$pressed.iterator();
            while (iterator.hasNext()) {
                KeyMapping mapping = iterator.next();
                ModifiedKeyMapping binding = (ModifiedKeyMapping) mapping;
                if (key.equals(binding.syncedKeybinds$key()) || !binding.syncedKeybinds$modifier().isHeld()) {
                    mapping.setDown(false);
                    iterator.remove();
                }
            }
        }
        List<KeyMapping> routed = syncedKeybinds$routed(key);
        if (routed == null) {
            return;
        }
        for (KeyMapping mapping : routed) {
            mapping.setDown(down);
            if (down) {
                syncedKeybinds$pressed.add(mapping);
            }
        }
        ci.cancel();
    }

    @Redirect(method = "setAll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;setDown(Z)V"))
    private static void syncedKeybinds$restoreHeldKeys(KeyMapping mapping, boolean down) {
        List<KeyMapping> routed = syncedKeybinds$routed(((ModifiedKeyMapping) mapping).syncedKeybinds$key());
        boolean selected = down && (routed == null || routed.contains(mapping));
        mapping.setDown(selected);
        if (selected && routed != null) {
            syncedKeybinds$pressed.add(mapping);
        }
    }

    @Inject(method = "releaseAll", at = @At("HEAD"))
    private static void syncedKeybinds$releaseAll(CallbackInfo ci) {
        syncedKeybinds$pressed.clear();
    }

    // Fabric API can call the shared dispatcher directly while a screen is open.
    @Inject(method = {"forAllKeyMappings", "method_74179"}, at = @At("HEAD"),
            remap = false, require = 0, cancellable = true)
    private static void syncedKeybinds$dispatch(InputConstants.Key key, Consumer<KeyMapping> action, CallbackInfo ci) {
        List<KeyMapping> routed = syncedKeybinds$routed(key);
        if (routed != null) {
            routed.forEach(action);
            ci.cancel();
        }
    }

    @Inject(method = "setDown", at = @At("HEAD"))
    private void syncedKeybinds$trackScreenChord(boolean down, CallbackInfo ci) {
        if (down && syncedKeybinds$modifier() != KeyModifier.NONE && syncedKeybinds$modifier().isHeld()) {
            syncedKeybinds$pressed.add((KeyMapping) (Object) this);
        }
    }

    @Unique
    private static List<KeyMapping> syncedKeybinds$routed(InputConstants.Key key) {
        if (syncedKeybinds$modifiedCount == 0 || key.equals(InputConstants.UNKNOWN)) {
            return null;
        }
        List<KeyMapping> plain = new ArrayList<>();
        List<KeyMapping> modified = new ArrayList<>();
        KeyModifier selectedModifier = KeyModifier.NONE;
        boolean hasChord = false;
        for (KeyMapping mapping : ALL.values()) {
            ModifiedKeyMapping binding = (ModifiedKeyMapping) mapping;
            if (!key.equals(binding.syncedKeybinds$key()) || !FabricInputContext.isActive(mapping)) {
                continue;
            }
            KeyModifier modifier = binding.syncedKeybinds$modifier();
            if (modifier == KeyModifier.NONE) {
                plain.add(mapping);
            } else {
                hasChord = true;
                if (modifier.ordinal() <= selectedModifier.ordinal() && modifier.isHeld()) {
                    if (modifier != selectedModifier) {
                        modified.clear();
                        selectedModifier = modifier;
                    }
                    modified.add(mapping);
                }
            }
        }
        if (!hasChord) {
            return null;
        }
        if (!modified.isEmpty()) {
            return modified;
        }
        // Older releases store one mapping per input and use the last registered one.
        if (MAP.get(key) instanceof KeyMapping && !plain.isEmpty()) {
            return List.of(plain.getLast());
        }
        return plain;
    }
}

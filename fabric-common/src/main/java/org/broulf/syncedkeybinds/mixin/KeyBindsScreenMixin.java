package org.broulf.syncedkeybinds.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import org.broulf.syncedkeybinds.KeyCapture;
import org.broulf.syncedkeybinds.KeyModifier;
import org.broulf.syncedkeybinds.VersionAccess;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyBindsScreen.class)
abstract class KeyBindsScreenMixin implements KeyCapture {
    @Shadow public KeyMapping selectedKey;
    @Shadow private KeyBindsList keyBindsList;
    @Unique private InputConstants.Key syncedKeybinds$pendingModifier;

    @Override
    public boolean syncedKeybinds$captureModifier(InputConstants.Key key) {
        if (KeyModifier.forKey(key) == KeyModifier.NONE) {
            syncedKeybinds$pendingModifier = null;
            return false;
        }
        syncedKeybinds$pendingModifier = key;
        return true;
    }

    @Inject(method = "keyPressed", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/client/gui/screens/options/controls/KeyBindsScreen;selectedKey:Lnet/minecraft/client/KeyMapping;"),
            cancellable = true)
    private void syncedKeybinds$waitForChord(CallbackInfoReturnable<Boolean> cir) {
        if (syncedKeybinds$pendingModifier != null) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public void syncedKeybinds$finishReleasedModifier() {
        InputConstants.Key pending = syncedKeybinds$pendingModifier;
        if (pending == null || VersionAccess.isKeyDown(pending.getValue())) {
            return;
        }
        syncedKeybinds$pendingModifier = null;
        KeyMapping mapping = selectedKey;
        if (mapping != null) {
            selectedKey = null;
            mapping.setKey(pending);
            KeyMapping.resetMapping();
            keyBindsList.refreshEntries();
            Minecraft.getInstance().options.save();
        }
    }
}

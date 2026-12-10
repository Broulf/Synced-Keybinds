package org.broulf.syncedkeybinds.mixin;

import net.minecraft.client.Minecraft;
import org.broulf.syncedkeybinds.KeybindSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void syncedKeybinds$tick(CallbackInfo ci) {
        KeybindSync.INSTANCE.onTick((Minecraft) (Object) this);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void syncedKeybinds$close(CallbackInfo ci) {
        KeybindSync.INSTANCE.onShutdown((Minecraft) (Object) this);
    }
}

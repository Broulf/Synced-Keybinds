package org.broulf.syncedkeybinds;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = SyncedKeybinds.MODID, dist = Dist.CLIENT)
public class SyncedKeybinds {
    public static final String MODID = "syncedkeybinds";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SyncedKeybinds() {
        KeybindSync sync = new KeybindSync();
        NeoForge.EVENT_BUS.addListener(sync::onTick);
        NeoForge.EVENT_BUS.addListener(sync::onShutdown);
    }
}

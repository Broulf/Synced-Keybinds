package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;

public interface ModifiedKeyMapping {
    InputConstants.Key syncedKeybinds$key();

    KeyModifier syncedKeybinds$modifier();

    void syncedKeybinds$setModifier(KeyModifier modifier);
}

package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;

public interface KeyCapture {
    boolean syncedKeybinds$captureModifier(InputConstants.Key key);

    void syncedKeybinds$finishReleasedModifier();
}

package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;

public enum KeyModifier {
    SHIFT("shift"),
    CONTROL(System.getProperty("os.name", "").startsWith("Mac") ? "win" : "control"),
    ALT("alt"),
    NONE("");

    private static final KeyModifier[] MODIFIERS = {SHIFT, CONTROL, ALT};
    private final String keyName;

    KeyModifier(String keyName) {
        this.keyName = keyName;
    }

    public boolean isHeld() {
        if (this == NONE) {
            return true;
        }
        return VersionAccess.isKeyDown(left().getValue())
                || VersionAccess.isKeyDown(right().getValue());
    }

    public Component label() {
        return left().getDisplayName();
    }

    private InputConstants.Key left() {
        return InputConstants.getKey("key.keyboard.left." + keyName);
    }

    private InputConstants.Key right() {
        return InputConstants.getKey("key.keyboard.right." + keyName);
    }

    public static KeyModifier forKey(InputConstants.Key key) {
        for (KeyModifier modifier : MODIFIERS) {
            if (key.equals(modifier.left()) || key.equals(modifier.right())) {
                return modifier;
            }
        }
        return NONE;
    }

    public static KeyModifier held() {
        for (KeyModifier modifier : MODIFIERS) {
            if (modifier.isHeld()) {
                return modifier;
            }
        }
        return NONE;
    }
}

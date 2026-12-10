package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;

final class LegacyAssignments {
    static KeybindProfile.Assignment encode(InputConstants.Key key, KeyModifier modifier) {
        return new KeybindProfile.Assignment(KeybindProfile.KeyType.valueOf(key.getType().name()),
                key.getValue(), modifier);
    }

    static InputConstants.Key decode(KeybindProfile.Assignment assignment) {
        if (assignment.sdlCode() != null) {
            return null;
        }
        return InputConstants.Type.valueOf(assignment.type().name()).getOrCreate(assignment.code());
    }
}

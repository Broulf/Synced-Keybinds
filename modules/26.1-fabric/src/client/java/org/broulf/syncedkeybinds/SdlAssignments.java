package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.HashMap;
import java.util.Map;

final class SdlAssignments {
    private static final Map<Integer, Integer> TO_SDL = new HashMap<>();
    private static final Map<Integer, Integer> TO_GLFW = new HashMap<>();

    static {
        var codes = RuntimeMembers.properties("/syncedkeybinds/sdl-key-codes.properties");
        for (String code : codes.stringPropertyNames()) {
            int glfw = Integer.parseInt(code);
            int sdl = Integer.parseInt(codes.getProperty(code));
            TO_SDL.put(glfw, sdl);
            TO_GLFW.put(sdl, glfw);
        }
    }

    private SdlAssignments() {}

    static KeybindProfile.Assignment encode(InputConstants.Key key, KeyModifier modifier) {
        int code = key.getValue();
        if (key.getType() == InputConstants.Type.MOUSE) {
            int legacy = switch (code) {
                case 2 -> 2;
                case 3 -> 1;
                default -> code - 1;
            };
            return new KeybindProfile.Assignment(KeybindProfile.KeyType.MOUSE, legacy, modifier);
        }
        Integer legacy = TO_GLFW.get(code);
        return legacy == null
                ? new KeybindProfile.Assignment(KeybindProfile.KeyType.KEYSYM, -1, modifier, code)
                : new KeybindProfile.Assignment(KeybindProfile.KeyType.KEYSYM, legacy, modifier);
    }

    static InputConstants.Key decode(KeybindProfile.Assignment assignment) {
        int code = assignment.code();
        if (assignment.type() == KeybindProfile.KeyType.MOUSE) {
            int sdl = switch (code) {
                case 1 -> 3;
                case 2 -> 2;
                default -> code + 1;
            };
            return InputConstants.Type.MOUSE.getOrCreate(sdl);
        }
        if (assignment.type() == KeybindProfile.KeyType.SCANCODE) {
            return null;
        }
        Integer sdl = assignment.sdlCode() == null ? TO_SDL.get(code) : assignment.sdlCode();
        return sdl == null ? null : InputConstants.UNKNOWN.getType().getOrCreate(sdl);
    }
}

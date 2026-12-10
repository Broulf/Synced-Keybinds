package org.broulf.syncedkeybinds;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class VersionAccess {
    private static final MappingResolver MAPPINGS = FabricLoader.getInstance().getMappingResolver();
    private static final Method WINDOW_HANDLE = method(Window.class, "class_1041", "method_4490", "()J");
    private static final Method CATEGORY = categoryGetter();
    private static final Method CATEGORY_LABEL = CATEGORY.getReturnType() == String.class ? null
            : method(CATEGORY.getReturnType(), "class_304$class_11900", "method_74697", "()Lnet/minecraft/class_2561;");
    private static final Map<String, Method> OPTIONS = videoOptions();

    private VersionAccess() {}

    public static Screen screen(Minecraft minecraft) {
        return minecraft.screen;
    }

    public static boolean isKeyDown(int code) {
        Window window = Minecraft.getInstance().getWindow();
        return org.lwjgl.glfw.GLFW.glfwGetKey((long) RuntimeMembers.invoke(WINDOW_HANDLE, window), code)
                == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    static String categoryKey(KeyMapping mapping) {
        Object category = RuntimeMembers.invoke(CATEGORY, mapping);
        if (category instanceof String key) {
            return key;
        }
        Component label = (Component) RuntimeMembers.invoke(CATEGORY_LABEL, category);
        return label.getContents() instanceof TranslatableContents translated ? translated.getKey() : label.getString();
    }

    static OptionInstance<?> videoOption(Options options, String id) {
        Method getter = OPTIONS.get(id);
        return getter == null ? null : (OptionInstance<?>) RuntimeMembers.invoke(getter, options);
    }

    static void reloadGraphicsMode(Minecraft minecraft) {
        minecraft.levelRenderer.allChanged();
    }

    static String writeMode(VideoMode mode) {
        return mode.write();
    }

    static Optional<VideoMode> supportedMode(Monitor monitor, String mode) {
        return VideoMode.read(mode).filter(candidate -> monitor.getVideoModeIndex(candidate) >= 0);
    }

    static KeybindProfile.Assignment encodeKey(InputConstants.Key key, KeyModifier modifier) {
        return LegacyAssignments.encode(key, modifier);
    }

    static InputConstants.Key decodeKey(KeybindProfile.Assignment assignment) {
        return LegacyAssignments.decode(assignment);
    }

    private static Method categoryGetter() {
        Method legacy = method(KeyMapping.class, "class_304", "method_1423", "()Ljava/lang/String;");
        return legacy != null ? legacy
                : method(KeyMapping.class, "class_304", "method_1423", "()Lnet/minecraft/class_304$class_11900;");
    }

    private static Map<String, Method> videoOptions() {
        Map<String, Method> getters = new HashMap<>();
        var ids = RuntimeMembers.properties("/syncedkeybinds/video-options.properties");
        for (String id : ids.stringPropertyNames()) {
            Method getter = method(Options.class, "class_315", ids.getProperty(id), "()Lnet/minecraft/class_7172;");
            if (getter != null) {
                getters.put(id, getter);
            }
        }
        return Map.copyOf(getters);
    }

    private static Method method(Class<?> owner, String intermediaryOwner, String name, String descriptor) {
        String runtimeName = MAPPINGS.mapMethodName("intermediary", "net.minecraft." + intermediaryOwner, name, descriptor);
        return RuntimeMembers.method(owner, runtimeName);
    }
}

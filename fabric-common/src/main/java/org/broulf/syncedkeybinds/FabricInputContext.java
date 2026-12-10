package org.broulf.syncedkeybinds;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;

/** Preserves the activation rules of Fabric API bindings when dispatching a chord. */
public final class FabricInputContext {
    private static final Method GET_CONTEXT = RuntimeMembers.method(KeyMapping.class, "fabric_getContext");
    private static final Method IS_ACTIVE = GET_CONTEXT == null ? null
            : RuntimeMembers.method(GET_CONTEXT.getReturnType(), "isActive", Minecraft.class);

    private FabricInputContext() {}

    public static boolean isActive(KeyMapping mapping) {
        if (IS_ACTIVE == null) {
            return true;
        }
        Object context = RuntimeMembers.invoke(GET_CONTEXT, mapping);
        return context == null || Boolean.TRUE.equals(RuntimeMembers.invoke(IS_ACTIVE, context, Minecraft.getInstance()));
    }
}

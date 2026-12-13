package net.mehvahdjukaar.vista.integration.entity_culling;


import net.minecraft.world.entity.Entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

public class EntityCullingCompat {

    //reflections as the mod does not allow redistribution... tbh i almsot not added this because of that....
    private static final Field CULLING_ENABLED_FIELD;
    private static final MethodHandle SET_CULLED;

    static {
        try {
            var entityCullingModBase = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase");
            CULLING_ENABLED_FIELD = entityCullingModBase.getField("enabled");
            CULLING_ENABLED_FIELD.setAccessible(true);
            Class<?> cullable;
            try {
                cullable = Class.forName("dev.tr7zw.entityculling.access.Cullable");
            } catch (ClassNotFoundException e) {
                //some versions have it here instead ffs
                cullable = Class.forName("dev.tr7zw.entityculling.versionless.access.Cullable");
            }
            SET_CULLED = MethodHandles.lookup().findVirtual(cullable, "setCulled", MethodType.methodType(void.class, boolean.class));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static Runnable decorateRenderWithoutCulling(Runnable task) {

        return () -> {
            //EntityCullingModBase.enabled = false;
            try {
                boolean oldState = CULLING_ENABLED_FIELD.getBoolean(null);
                try {
                    CULLING_ENABLED_FIELD.set(null, false);
                    task.run();
                } finally {
                    CULLING_ENABLED_FIELD.set(null, oldState);
                }
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
            //EntityCullingModBase.enabled = false;

        };
    }

    public static void markSeen(Entity entity) {
        try {
            SET_CULLED.invoke(entity, false);
        } catch (Throwable ignored) {
        }
    }
}

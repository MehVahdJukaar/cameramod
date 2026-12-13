package net.mehvahdjukaar.vista.mixins.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.caffeinemc.mods.sodium.client.render.immediate.CloudRenderer;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.mehvahdjukaar.vista.client.textures.perspective.PerspectiveTexture;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

@Pseudo
@Mixin(value = CloudRenderer.class, remap = false)
public class CompatSodiumCloudsMixin {

    @Shadow
    @Nullable
    private CloudRenderer.CloudGeometry builtGeometry;

    @Unique
    private final Map<PerspectiveTexture, CloudRenderer.CloudGeometry> vista$geometryPerFeed = new HashMap<>();

    @WrapMethod(method = "render")
    private void vista$avoidRemeshing(Camera camera, ClientLevel level, Matrix4f projectionMatrix, PoseStack poseStack,
                                      float ticks, float tickDelta, Operation<Void> original) {
        PerspectiveTexture texture = VistaLevelRenderer.getCurrentTexture();
        if (texture == null) {
            original.call(camera, level, projectionMatrix, poseStack, ticks, tickDelta);
            return;
        }
        if (!vista$geometryPerFeed.containsKey(texture)) {
            vista$geometryPerFeed.entrySet().removeIf(e -> {
                if (!e.getKey().isClosed()) {
                    return false;
                }
                vista$close(e.getValue());
                return true;
            });
        }

        CloudRenderer.CloudGeometry mainGeometry = this.builtGeometry;
        this.builtGeometry = vista$geometryPerFeed.get(texture);
        try {
            original.call(camera, level, projectionMatrix, poseStack, ticks, tickDelta);
        } finally {
            vista$geometryPerFeed.put(texture, builtGeometry);
            this.builtGeometry = mainGeometry;
        }
    }

    @Inject(method = "destroy", at = @At("TAIL"))
    private void vista$destroyFedsGeo(CallbackInfo ci) {
        for (var g : vista$geometryPerFeed.values()) {
            vista$close(g);
        }
        vista$geometryPerFeed.clear();
    }

    @Unique
    private static void vista$close(@Nullable CloudRenderer.CloudGeometry geometry) {
        if (geometry == null) {
            return;
        }
        VertexBuffer buffer = geometry.vertexBuffer();
        if (buffer != null) buffer.close();
    }
}

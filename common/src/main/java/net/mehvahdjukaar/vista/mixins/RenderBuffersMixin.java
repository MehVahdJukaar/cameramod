package net.mehvahdjukaar.vista.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.mehvahdjukaar.vista.client.renderer.ProjectorShadowMapRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Mixin;

//safety net basically
//geckolib armor ignores the buffer it's given and grabs this one. wrap since iris hijacks the getter. cuz course it does
@Mixin(RenderBuffers.class)
public class RenderBuffersMixin {

    @WrapMethod(method = "bufferSource")
    private MultiBufferSource.BufferSource vista$whyDoesIrisHijackThisWhenShaderpacksAreOff(Operation<MultiBufferSource.BufferSource> original) {
        if (ProjectorShadowMapRenderer.isRenderingShadowmap()) {
            return ProjectorShadowMapRenderer.getBuffers();
        }
        return original.call();
    }
}

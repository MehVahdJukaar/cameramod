package net.mehvahdjukaar.vista.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.mehvahdjukaar.vista.client.chunk_tracking.ClientPinnedChunksManager;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.mehvahdjukaar.vista.common.projector.ProjectorBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {

    @Unique
    private Vec3 vista$mainSkyColor = null;

    @Inject(method = "unload", at = @At("HEAD"), cancellable = true)
    private void vista$keepPinnedChunkAlive(LevelChunk chunk, CallbackInfo ci) {
        if (ClientPinnedChunksManager.isPinned(chunk)) {
            ci.cancel();
        }
    }

    @Inject(method = "setBlocksDirty", at = @At("HEAD"))
    private void vista$setBlocksDirty(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        ProjectorBlockEntity.onClientBlockChanged((ClientLevel) (Object) this, pos);
    }

    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true)
    private void vista$reuseMainSkyColor(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if ((vista$mainSkyColor != null) && VistaLevelRenderer.isRenderingMirrorOfMainView()) {
            cir.setReturnValue(vista$mainSkyColor);
        }
    }


    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private Vec3 vista$storeMainSkyColor(Vec3 original) {
        if (!VistaLevelRenderer.isRenderingExtraView()) {
            vista$mainSkyColor = original;
        }
        return original;
    }
}

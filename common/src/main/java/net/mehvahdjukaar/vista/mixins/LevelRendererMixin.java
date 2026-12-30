package net.mehvahdjukaar.vista.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.client.chunk_tracking.ILevelRendererExt;
import net.mehvahdjukaar.vista.client.chunk_tracking.IViewAreaExt;
import net.mehvahdjukaar.vista.client.renderer.LevelRendererFrustumState;
import net.mehvahdjukaar.vista.client.renderer.ProjectorBlockEntityRenderer;
import net.mehvahdjukaar.vista.client.renderer.ProjectorShadowMapRenderer;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.entity_culling.EntityCullingCompat;
import net.mehvahdjukaar.vista.integration.supernatural.SupernaturalCompat;
import net.mehvahdjukaar.vista.integration.vampirism.VampirismCompat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin implements ILevelRendererExt {

    @Shadow
    public SectionOcclusionGraph sectionOcclusionGraph;

    @Shadow @Nullable
    public ViewArea viewArea;

    @Unique
    @Override
    public void vista$refreshPinnedSections() {
        LevelRendererFrustumState.removePinnedFromVisibleSections((LevelRenderer) (Object) this);
        if (viewArea instanceof IViewAreaExt va) {
            va.vista$rebuildPinnedSections();
        }
        if (sectionOcclusionGraph != null) {
            sectionOcclusionGraph.invalidate();
        }
        LevelRendererFrustumState.invalidateManagedGraphs();
    }

    @ModifyReturnValue(method = "shouldShowEntityOutlines", at = @At(value = "RETURN"))
    public boolean vista$disableEntityOutlines(boolean original) {
        if (VistaLevelRenderer.isRenderingVistaPass() || ProjectorShadowMapRenderer.isRenderingShadowmap()) {
            return false;
        }
        return original;
    }

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;isDetached()Z"),
            require = 1)
    public boolean vista$isCameraDetached(boolean original) {
        if (VistaLevelRenderer.isRenderingVistaPass()) {
            return true;
        }
        return original;
    }

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getEntity()Lnet/minecraft/world/entity/Entity;",
            ordinal = 3), require = 1)
    public Entity vista$getActualPlayer(Entity original, @Local(ordinal = 0) Entity entity) {
        if (VistaLevelRenderer.isRenderingVistaPass() && entity instanceof LocalPlayer) {
            return entity;
        }
        return original;
    }


    @Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
    private void vista$hideMirrorInvisibleEntities(Entity entity, double camX, double camY, double camZ,
                                                   float partialTick, PoseStack poseStack,
                                                   MultiBufferSource bufferSource, CallbackInfo ci) {
        if (!VistaLevelRenderer.isRenderingVistaPass()) return;

        boolean mirror = VistaLevelRenderer.isRenderingMirrorReflection();
        boolean tv = VistaLevelRenderer.isRenderingCameraFeed();

        boolean hidden = (mirror && entity.getType().is(VistaMod.CANT_SEE_THROUGH_MIRROR))
                || (tv && entity.getType().is(VistaMod.CANT_SEE_THROUGH_TV))
                || vista$isPastRenderDistance(entity, camX, camY, camZ);

        if (!hidden && (mirror || tv) && entity instanceof LivingEntity living) {
            hidden = (CompatHandler.SUPERNATURAL && SupernaturalCompat.isVampire(living))
                    || (CompatHandler.VAMPIRISM && living instanceof Player player && VampirismCompat.isVampire(player));
        }

        if (hidden) ci.cancel();
        else if (CompatHandler.ENTITYCULLING) {
            EntityCullingCompat.markSeen(entity);
        }
    }

    @Unique
    private static boolean vista$isPastRenderDistance(Entity entity, double camX, double camY, double camZ) {
        if (SableCompanion.INSTANCE.isInPlotGrid(entity.level(), entity.blockPosition())) return false;

        float dist = Minecraft.getInstance().gameRenderer.getRenderDistance();
        return !entity.getBoundingBoxForCulling().intersects(camX - dist, camY - dist, camZ - dist,
                camX + dist, camY + dist, camZ + dist);
    }

    @Inject(method = "setupRender", at = @At("HEAD"), cancellable = true)
    public void vista$alterSetupRender(Camera camera, Frustum frustum, boolean hasCapturedFrustum, boolean isSpectator, CallbackInfo ci) {
        if (VistaLevelRenderer.onSetupRenderer((LevelRenderer) (Object) this, camera, frustum, hasCapturedFrustum, isSpectator)) {
            ci.cancel();
        }
    }

    @Inject(method = "onChunkLoaded", at = @At("HEAD"))
    public void vista$onChunkLoaded(ChunkPos chunkPos, CallbackInfo ci) {
        LevelRendererFrustumState.onChunkLoaded(chunkPos, this.sectionOcclusionGraph);
    }

    @Inject(method = "addRecentlyCompiledSection", at = @At("HEAD"))
    public void vista$onRecentlyCompiledSection(SectionRenderDispatcher.RenderSection renderSection, CallbackInfo ci) {
        LevelRendererFrustumState.onRecentlyCompiledSection(renderSection, this.sectionOcclusionGraph);
    }

    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"))
    private void vista$dirtyPinnedSection(int sectionX, int sectionY, int sectionZ, boolean reRenderOnMainThread, CallbackInfo ci) {
        if (viewArea instanceof IViewAreaExt va
                && VistaModClient.CLIENT_EXTRA_CHUNK_VIEW_DATA.containsChunk(sectionX, sectionZ)) {
            va.vista$setPinnedSectionDirty(sectionX, sectionY, sectionZ, reRenderOnMainThread);
        }
    }

    @ModifyReturnValue(method = "isSectionCompiled", at = @At("RETURN"))
    private boolean vista$pinnedSectionCompiled(boolean original, BlockPos pos) {
        if (original) return true;
        int secX = SectionPos.blockToSectionCoord(pos.getX());
        int secZ = SectionPos.blockToSectionCoord(pos.getZ());
        if (viewArea instanceof IViewAreaExt va
                && VistaModClient.CLIENT_EXTRA_CHUNK_VIEW_DATA.containsChunk(secX, secZ)) {
            return va.vista$isPinnedSectionCompiled(secX, SectionPos.blockToSectionCoord(pos.getY()), secZ);
        }
        return original;
    }

    @Inject(method = "allChanged", at = @At("TAIL"))
    public void vista$onAllChanged(CallbackInfo ci) {
        LevelRendererFrustumState.onLevelRendererAllChanged();
    }

    // neo and fabric have events for this but not on every loader, and cancelled event would break push pop pairing
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void vista$startProjectorPass(CallbackInfo ci) {
        //if (VistaLevelRenderer.isRenderingLiveFeed()) return;
        ProjectorBlockEntityRenderer.onLevelRenderStart();
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V",
            args = "ldc=translucent"))
    private void vista$renderProjectorImages(CallbackInfo ci, @Local(argsOnly = true) Camera camera,
                                             @Local(argsOnly = true, ordinal = 0) Matrix4f frustumMatrix) {
        ProjectorBlockEntityRenderer.renderQueued(camera.getPosition(), frustumMatrix);
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void vista$endProjectorPass(CallbackInfo ci) {
        // if (VistaLevelRenderer.isRenderingLiveFeed()) return;
        ProjectorBlockEntityRenderer.endLevelPass();
    }
}

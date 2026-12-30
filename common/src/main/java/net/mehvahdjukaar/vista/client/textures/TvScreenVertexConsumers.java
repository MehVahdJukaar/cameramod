package net.mehvahdjukaar.vista.client.textures;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.api.client.ScreenOverlay;
import net.mehvahdjukaar.vista.client.VistaRenderTypes;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.mehvahdjukaar.vista.common.tv.IntAnimationState;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.function.Function;

public class TvScreenVertexConsumers {
    private static final ResourceLocation WHITE_TEXTURE = VistaMod.res("textures/cassette_tape/white.png");
    private static final ResourceLocation DUMMY_TEXTURE = VistaMod.res("textures/cassette_tape/color_bars_static.png");

    private static final Map<Smile, ResourceLocation> SMILES = Map.of(
            Smile.HAPPY, VistaModClient.SMILE_SCREEN,
            Smile.NEUTRAL, VistaModClient.NEUTRAL_SCREEN,
            Smile.SAD, VistaModClient.SAD_SCREEN
    );

    private static boolean projecting = false;

    private enum Smile {
        HAPPY, NEUTRAL, SAD;

        public static Smile fromHealth(LivingEntity entity) {
            float health = entity.getHealth() / entity.getMaxHealth();
            if (health > 0.66f) {
                return HAPPY;
            } else if (health > 0.33f) {
                return NEUTRAL;
            } else {
                return SAD;
            }
        }
    }

    public static VertexConsumer getNoiseVC(MultiBufferSource buffer, Vec2i scale, IntAnimationState switchAnim) {
        return createVC(DUMMY_TEXTURE, scale, 1, 1,
                ScreenOverlay.NONE, switchAnim, IntAnimationState.MAX_ANIM, buffer::getBuffer);
    }

    public static @NotNull VertexConsumer getDownloadingVc(MultiBufferSource buffer, Vec2i scale, int progressPercent, IntAnimationState switchAnim) {
        return createProgressStripVC(buffer, VistaModClient.DOWNLOADING_SCREEN, scale, progressPercent, ScreenOverlay.NONE, switchAnim);
    }

    public static VertexConsumer getWhiteVC(MultiBufferSource buffer, Vec2i scale) {
        return getSingleTextureVC(buffer, WHITE_TEXTURE, ScreenOverlay.NONE, scale, IntAnimationState.NO_ANIM, IntAnimationState.NO_ANIM);
    }

    public static boolean isProjecting() {
        return projecting;
    }

    public static VertexConsumer getChannelVC(MultiBufferSource buffer, ResourceLocation assetId, Vec2i scale, int tickCount) {
        return getAnimatedStripVC(buffer, assetId, scale, tickCount, ScreenOverlay.NONE, IntAnimationState.NO_ANIM, IntAnimationState.NO_ANIM);
    }

    public static VertexConsumer getSmileTapeVC(MultiBufferSource buffer, LivingEntity player) {
        Smile smile = Smile.fromHealth(player);
        ResourceLocation id = SMILES.get(smile);
        Vec2i scale = new Vec2i(12, 12);//always on a 1x1 tv
        return getAnimatedStripVC(buffer, id, scale, player.tickCount, ScreenOverlay.NONE, IntAnimationState.NO_ANIM, IntAnimationState.NO_ANIM);
    }

    public static VertexConsumer getAnimatedStripVC(MultiBufferSource buffer,
                                                    ResourceLocation id,
                                                    Vec2i scale, int tickCount,
                                                    ScreenOverlay overlay,
                                                    IntAnimationState switchAnim,
                                                    IntAnimationState noiseAnim) {
        return createStripVC(buffer, id, scale, tickCount, overlay, switchAnim, noiseAnim, false);
    }

    private static VertexConsumer createProgressStripVC(MultiBufferSource buffer,
                                                        ResourceLocation id,
                                                        Vec2i scale, int progressPercent,
                                                        ScreenOverlay overlay,
                                                        IntAnimationState switchAnim) {
        return createStripVC(buffer, id, scale, progressPercent, overlay, switchAnim, IntAnimationState.NO_ANIM, true);
    }

    private static VertexConsumer createStripVC(MultiBufferSource buffer,
                                                ResourceLocation id,
                                                Vec2i scale, int value,
                                                ScreenOverlay overlay,
                                                IntAnimationState switchAnim,
                                                IntAnimationState noiseAnim,
                                                boolean directFrameIndex) {
        AnimatedStripTexture animatedStrip = CassetteTexturesManager.INSTANCE.getAnimatedTexture(id);
        if (animatedStrip == null) {
            return getNoiseVC(buffer, scale, switchAnim); //missing
        }

        ResourceLocation textureId = animatedStrip.getTextureLocation();
        AnimationStripData stripData = animatedStrip.getStripData();
        int frameIndex = directFrameIndex ? progressToFrameIndex(stripData, value) : value;

        return createVC(textureId, scale, stripData.frameRelativeW(), stripData.frameRelativeH(),
                overlay, switchAnim, noiseAnim, rt ->
                        new AnimatedStripVertexConsumer(frameIndex, stripData, buffer.getBuffer(rt), directFrameIndex));
    }

    private static int progressToFrameIndex(AnimationStripData stripData, int progressPercent) {
        int clamped = Mth.clamp(progressPercent, 0, 100);
        int maxFrameIndex = Math.max(0, stripData.frameCount() - 1);
        return Mth.clamp(Math.round(clamped * maxFrameIndex / 100.0f), 0, maxFrameIndex);
    }

    public static VertexConsumer getSingleTextureVC(MultiBufferSource buffer,
                                                    ResourceLocation textureId,
                                                    ScreenOverlay overlay,
                                                    Vec2i scale,
                                                    IntAnimationState switchAnim,
                                                    IntAnimationState noiseAnim) {
        return createVC(textureId, scale, 1, 1,
                overlay, switchAnim, noiseAnim, buffer::getBuffer);
    }

    public static VertexConsumer createVC(ResourceLocation texture,
                                          Vec2i scale, float frameW, float frameH,
                                          ScreenOverlay overlay,
                                          IntAnimationState switchAnim,
                                          IntAnimationState noiseAnim,
                                          Function<RenderType, VertexConsumer> func) {
        if (projecting) {
            //return func.apply(RenderType.entityTranslucentEmissive(texture));
            return func.apply(VistaRenderTypes.projectedImage(texture, frameW, frameH));
        }
        boolean hasSfx = hasSfx();
        if (!hasSfx && switchAnim.isDecreasing()) return EMPTY_VC;

        RenderType rt = hasSfx ?
                VistaRenderTypes.crtRenderType(texture, scale,
                        frameW, frameH,
                        switchAnim, noiseAnim, overlay) :
                RenderType.entitySolid(texture); //for normal
        return func.apply(rt);
    }


    public static void setProjecting(boolean projecting) {
        TvScreenVertexConsumers.projecting = projecting;
    }

    public static boolean hasSfx() {
        return !VistaLevelRenderer.isRenderingVistaPass() &&
                Minecraft.getInstance().options.graphicsMode().get() != GraphicsStatus.FAST
                && ClientConfigs.SCREEN_EFFECTS.get();
    }

    //plain render type z fights with the block
    public static float getScreenZOffset() {
        if (hasSfx()) {
            return 0;
        }
        return -0.005f;
    }


    private static final VertexConsumer EMPTY_VC = new VertexConsumer() {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            return this;
        }
    };

}

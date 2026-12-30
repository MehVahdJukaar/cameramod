package net.mehvahdjukaar.vista.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.LensOverlayContext;
import net.mehvahdjukaar.vista.api.client.ViewFinderLens;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ViewFinderHud implements LayeredDraw.Layer {

    private static final ResourceLocation BAR_SPRITE = VistaMod.res("hud/bar");
    private static final ResourceLocation INDICATOR_SPRITE = VistaMod.res("hud/indicator");
    private static final ResourceLocation LOCKED_INDICATOR_SPRITE = VistaMod.res("hud/lock");
    private static final ResourceLocation OVERLAY = VistaMod.res("textures/gui/viewfinder_scope.png");

    public static final ViewFinderHud INSTANCE = new ViewFinderHud();

    protected final Minecraft mc;

    private float scopeScale;

    protected ViewFinderHud() {
        this.mc = Minecraft.getInstance();
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (mc.options.hideGui) return;

        float deltaTicks = deltaTracker.getGameTimeDeltaTicks();
        this.scopeScale = Mth.lerp(0.5F * deltaTicks, this.scopeScale, 1.125F);

        if (ViewFinderController.isActive()) {

            ViewFinderBlockEntity tile = ViewFinderController.getViewFinder();

            setupOverlayRenderState();
            int screenWidth = graphics.guiWidth();
            int screenHeight = graphics.guiHeight();

            renderSpyglassOverlay(graphics, this.scopeScale);
            renderBar(graphics, screenWidth, screenHeight, tile.getZoomLevel(), deltaTracker.getGameTimeDeltaPartialTick(false));

            Camera camera = mc.gameRenderer.getMainCamera();
            ViewFinderLens lens = VistaClientApi.getLensFor(tile.getDisplayedItem());
            lens.renderOverlay(graphics, new LensOverlayContext(tile, camera.getPosition(), camera.rotation(),
                    mc.options.fov().get() * tile.getFOVModifier(), screenWidth, screenHeight, false));

            restoreOverlayRenderState();
        }
    }

    public void setupOverlayRenderState() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
    }

    private void restoreOverlayRenderState() {
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }


    private void renderBar(GuiGraphics graphics, int screenWidth, int screenHeight, int zoomLevel, float partialTicks) {
        int xpBarLeft = screenWidth / 2 - 91;

        int xpBarTop = screenHeight - 32 + 3;
        graphics.blitSprite(BAR_SPRITE, xpBarLeft + 1, xpBarTop - 1 + 4, 180, 8);

        int zoomOffset = (zoomLevel - 1) * 4;

        if (ViewFinderController.isLocked()) {
            graphics.blitSprite(LOCKED_INDICATOR_SPRITE, xpBarLeft + zoomOffset, xpBarTop + 1, 9, 11);
        } else {
            graphics.blitSprite(INDICATOR_SPRITE, xpBarLeft + zoomOffset, xpBarTop + 5, 11, 7);
        }

        int color = 0xff8800;

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        String s = String.valueOf(zoomLevel);
        int i1 = (screenWidth - mc.font.width(s)) / 2;
        int j1 = screenHeight - 31 - 4;
        graphics.drawString(mc.font, s, i1 + 1, j1, 0, false);
        graphics.drawString(mc.font, s, i1 - 1, j1, 0, false);
        graphics.drawString(mc.font, s, i1, j1 + 1, 0, false);
        graphics.drawString(mc.font, s, i1, j1 - 1, 0, false);
        graphics.drawString(mc.font, s, i1, j1, color, false);
    }


    private void renderSpyglassOverlay(GuiGraphics guiGraphics, float scopeScale) {
        float f = (float) Math.min(guiGraphics.guiWidth(), guiGraphics.guiHeight());
        float scaleThing = Math.min((float) guiGraphics.guiWidth() / f, (float) guiGraphics.guiHeight() / f) * scopeScale;
        int i = Mth.floor(f * scaleThing);

        int j = Mth.floor(f * scaleThing);
        int k = (guiGraphics.guiWidth() - i) / 2;
        int l = (guiGraphics.guiHeight() - j) / 2;
        int i1 = k + i;
        int j1 = l + j;

        RenderSystem.enableBlend();
        guiGraphics.blit(OVERLAY, k, l, -90, 0.0F, 0.0F, i, j, i, j);
        RenderSystem.disableBlend();
        guiGraphics.fill(RenderType.guiOverlay(), 0, j1, guiGraphics.guiWidth(), guiGraphics.guiHeight(), -90, -16777216);
        guiGraphics.fill(RenderType.guiOverlay(), 0, 0, guiGraphics.guiWidth(), l, -90, -16777216);
        guiGraphics.fill(RenderType.guiOverlay(), 0, l, k, j1, -90, -16777216);
        guiGraphics.fill(RenderType.guiOverlay(), i1, l, guiGraphics.guiWidth(), j1, -90, -16777216);
    }

}
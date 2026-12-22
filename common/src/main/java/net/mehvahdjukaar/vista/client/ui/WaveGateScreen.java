package net.mehvahdjukaar.vista.client.ui;

import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.client.textures.web.WebTexturesManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.apache.commons.lang3.StringUtils;

import java.util.function.Consumer;

public class WaveGateScreen extends Screen {
    private static final Component EDIT = Component.translatable("gui.vista.wave_gate.edit");
    private static final Component BURN = Component.translatable("gui.vista.burned_cassette.edit");

    private EditBox editBox;
    private final String initialUrl;
    private final Consumer<String> onSave;
    // can only be written once so escape has to back out
    private final boolean oneShot;
    private boolean cancelled = false;

    public WaveGateScreen(String url, Consumer<String> onSave, boolean oneShot) {
        super(oneShot ? BURN : EDIT);
        this.initialUrl = url;

        // this.initialUrl = url.trim();
        this.onSave = onSave;
        this.oneShot = oneShot;
    }

    public static void open(String url, Consumer<String> onSave) {
        Minecraft.getInstance().setScreen(new WaveGateScreen(url, onSave, false));
    }

    public static void openOneShot(Consumer<String> onSave) {
        Minecraft.getInstance().setScreen(new WaveGateScreen("", onSave, true));
    }


    @Override
    public void init() {
        assert this.minecraft != null;

        int buttonSize = 20;
        int spacing = 4;
        int boxWidth = 360 - buttonSize - spacing;
        int totalWidth = boxWidth + spacing + buttonSize;
        int left = (this.width - totalWidth) / 2;
        int top = this.height / 4 + 10;

        this.editBox = new EditBox(this.font, left, top, boxWidth, 20, this.title) {
            protected MutableComponent createNarrationMessage() {
                return super.createNarrationMessage();
            }
        };
        this.editBox.setMaxLength(3000);
        this.editBox.setValue(initialUrl);
        this.addRenderableWidget(this.editBox);
        this.setInitialFocus(this.editBox);
        this.editBox.setFocused(true);

        // Square refresh button with a simple glyph icon, next to the text box
        Button refreshButton = SpriteIconButton.builder(Component.translatable("gui.vista.refresh"), (button) -> {
                    if (!initialUrl.isBlank()) {
                        WebTexturesManager.invalidateUrl(initialUrl);
                    }
                }, true)
                .size(buttonSize, buttonSize)
                .sprite(VistaModClient.REFRESH_ICON, 16, 16)
                .build();
        refreshButton.setX(left + boxWidth + spacing);
        refreshButton.setY(top);
        refreshButton.setTooltip(Tooltip.create(Component.translatable("gui.vista.refresh")));
        this.addRenderableWidget(refreshButton);

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> this.onDone()).bounds(this.width / 2 - 100, this.height / 4 + 120, 200, 20).build());
    }

    @Override
    public void removed() {
        if (cancelled) return;
        //update this client immediately
        String str = StringUtils.strip(this.editBox.getValue().trim(), "\"'");
        //  this.tile.setUrl(str); updated by packet layer
        this.onSave.accept(str);
    }

    private void onDone() {
        this.minecraft.setScreen(null);
    }

    @Override
    public void onClose() {
        this.cancelled = oneShot;
        this.onDone();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        } else if (keyCode != 257 && keyCode != 335) {
            return false;
        } else {
            this.onDone();
            return true;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 40, 16777215);
    }
}
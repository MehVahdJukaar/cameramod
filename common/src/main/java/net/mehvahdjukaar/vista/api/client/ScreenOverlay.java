package net.mehvahdjukaar.vista.api.client;

import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.VistaModClient;
import net.minecraft.resources.ResourceLocation;

public enum ScreenOverlay {
    NONE(VistaMod.res("missing")),
    PAUSE(VistaModClient.PAUSE_OVERLAY),
    PAUSE_PLAY(VistaModClient.PAUSE_PLAY_OVERLAY),
    LOADING(VistaModClient.LOADING_OVERLAY),
    DISCONNECT(VistaModClient.DISCONNECT_OVERLAY);

    public final ResourceLocation texture;

    ScreenOverlay(ResourceLocation texture) {
        this.texture = texture;
    }
}

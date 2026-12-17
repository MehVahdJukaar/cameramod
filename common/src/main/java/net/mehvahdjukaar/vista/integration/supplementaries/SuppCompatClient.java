package net.mehvahdjukaar.vista.integration.supplementaries;

import net.mehvahdjukaar.supplementaries.client.MobHeadShadersManager;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.client.ui.picture_tape.PictureTapeRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public class SuppCompatClient {

    public static void init() {
        PictureTapeRenderers.register(new BlackboardTapeEntryRenderer());
        VistaClientApi.registerLens(new SuppLens());
    }

    public static ResourceLocation getShaderForItem(Item item) {
        if (item == VistaMod.TV_ITEM.get()) return null;

        return MobHeadShadersManager.INSTANCE.getShaderPathForItem(item);
    }
}

package net.mehvahdjukaar.vista.integration.haunted_harvest;

import net.mehvahdjukaar.vista.client.ui.picture_tape.PictureTapeRenderers;

public class HauntedHarvestCompatClient {

    public static void init() {
        PictureTapeRenderers.register(new CarvedPumpkinTapeEntryRenderer());
    }
}

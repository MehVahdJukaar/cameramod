package net.mehvahdjukaar.vista.integration.the_beyond;

import net.mehvahdjukaar.vista.client.ui.picture_tape.PictureTapeRenderers;

public class TheBeyondCompatClient {
    public static void init() {
        PictureTapeRenderers.register(new SnapshotTapeEntryRenderer());
    }
}

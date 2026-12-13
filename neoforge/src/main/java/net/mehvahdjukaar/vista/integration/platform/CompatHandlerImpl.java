package net.mehvahdjukaar.vista.integration.platform;

import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.camera_mod.CameraModCompat;
import net.mehvahdjukaar.vista.integration.create.CreateCompat;
import net.mehvahdjukaar.vista.integration.the_beyond.TheBeyondCompat;

public class CompatHandlerImpl {
    public static void initPlat() {
        if (CompatHandler.CREATE) CreateCompat.init();
        if (CompatHandler.CAMERA_MOD) CameraModCompat.init();
        if (CompatHandler.THE_BEYOND) TheBeyondCompat.init();
    }

    public static void setupPlat() {
        if (CompatHandler.CREATE) CreateCompat.setup();
    }

}

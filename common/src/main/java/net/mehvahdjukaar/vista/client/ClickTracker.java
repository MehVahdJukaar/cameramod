package net.mehvahdjukaar.vista.client;

import net.minecraft.client.Minecraft;

public class ClickTracker {
    private final int repeatTicks;
    private int lastTick = -100;

    public ClickTracker(int repeatTicks) {
        this.repeatTicks = repeatTicks;
    }

    //false when its just the same click being held
    public boolean isNewClick() {
        int now = Minecraft.getInstance().gui.getGuiTicks();
        boolean isNew = now - lastTick > repeatTicks;
        lastTick = now;
        return isNew;
    }
}

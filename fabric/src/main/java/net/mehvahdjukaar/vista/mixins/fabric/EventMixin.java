package net.mehvahdjukaar.vista.mixins.fabric;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.fabric.api.event.Event;
import net.mehvahdjukaar.vista.client.platform.VistaClientPlatStuffImpl;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Event.class, remap = false)
public abstract class EventMixin {

    @ModifyReturnValue(method = "invoker", at = @At("RETURN"))
    private Object vista$hackSwapEmptyInvoker(Object original) {
        if (!VistaLevelRenderer.skipsModRenderEvents()) {
            return original;
        }
        Object empty = VistaClientPlatStuffImpl.getEmptyRenderEventInvoker((Event<?>) (Object) this);
        return empty != null ? empty : original;
    }
}

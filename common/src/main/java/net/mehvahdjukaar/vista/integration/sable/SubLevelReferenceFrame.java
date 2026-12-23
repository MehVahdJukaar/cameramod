package net.mehvahdjukaar.vista.integration.sable;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.mehvahdjukaar.moonlight.api.integration.SableCompat;
import net.mehvahdjukaar.vista.common.view_finder.WorldReferenceFrame;
import net.minecraft.core.Position;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public class SubLevelReferenceFrame extends WorldReferenceFrame {

    public SubLevelReferenceFrame(BlockEntity be) {
        super(be);
    }

    @Override
    public Vec3 position(Vec3 offset, float partialTicks) {
        return SableCompat.projectOutOfSubLevel(be, super.position(offset, partialTicks), partialTicks);
    }

    @Override
    public Quaternionf getRotation(float partialTicks) {
        return SableCompat.projectOutOfSubLevel(be, Vec3.ZERO, new Quaternionf(), partialTicks).orientation();
    }

    @Override
    public Vec3 velocity() {
        return SableCompanion.INSTANCE.getVelocity(be.getLevel(), (Position) super.position(Vec3.ZERO, 1));
    }
}

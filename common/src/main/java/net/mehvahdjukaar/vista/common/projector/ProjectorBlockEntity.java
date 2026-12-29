package net.mehvahdjukaar.vista.common.projector;

import net.mehvahdjukaar.moonlight.api.integration.SableCompat;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

public class ProjectorBlockEntity extends TVBlockEntity {

    public static final int DUST_RAYS = 8;
    public static final int MIN_FOV = 10;
    public static final int MAX_FOV = 90;
    public static final int MAX_SKEW = 45;
    public static final Vec2i SCREEN_PIXEL_SIZE = new Vec2i(60, 60);


    //client only
    private static final Set<ProjectorBlockEntity> PROJECTING = Collections.newSetFromMap(new WeakHashMap<>());

    @Nullable
    private PyramidGeometry projection;
    //0 is config default
    private int fov = 0;
    private int yaw = 0;
    private int pitch = 0;

    public ProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(VistaMod.PROJECTOR_TILE.get(), pos, state);
    }

    @Nullable
    public PyramidGeometry getProjection() {
        return projection;
    }

    public float getFov() {
        if (fov == 0) {
            return CommonConfigs.PROJECTOR_FOV.get();
        } else {
            return fov;
        }
    }

    public void setFov(int fov) {
        this.fov = Mth.clamp(fov, MIN_FOV, MAX_FOV);
        this.setChanged();
    }

    public int getYaw() {
        return yaw;
    }

    public void setYaw(int yaw) {
        this.yaw = Mth.clamp(yaw, -MAX_SKEW, MAX_SKEW);
        this.setChanged();
    }

    public int getPitch() {
        return pitch;
    }

    public void setPitch(int pitch) {
        this.pitch = Mth.clamp(pitch, -MAX_SKEW, MAX_SKEW);
        this.setChanged();
    }

    @Override
    public void saveAdditional(CompoundTag compound, HolderLookup.Provider registries) {
        super.saveAdditional(compound, registries);
        if (fov != 0) compound.putInt("Fov", fov);
        compound.putInt("Yaw", yaw);
        compound.putInt("Pitch", pitch);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int f = tag.getInt("Fov");
        if (f != 0) f = Mth.clamp(f, MIN_FOV, MAX_FOV);
        int y = Mth.clamp(tag.getInt("Yaw"), -MAX_SKEW, MAX_SKEW);
        int p = Mth.clamp(tag.getInt("Pitch"), -MAX_SKEW, MAX_SKEW);
        if (f != fov || y != yaw || p != pitch) {
            this.fov = f;
            this.yaw = y;
            this.pitch = p;
            this.projection = null;
        }
    }

    public PyramidGeometry rebuildProjection() {
        FrontAndTop orientation = getBlockState().getValue(ProjectorBlock.ORIENTATION);
        Vec3 lens = SableCompat.projectOutOfSubLevel(level, worldPosition.getCenter()
                .relative(orientation.front(), 0.51));
        Quaternionf rot = SableCompat.rotateOutOfSubLevel(level, worldPosition, ProjectorBlock.getLensRotation(orientation));
        this.projection = new PyramidGeometry(level, lens, rot,
                getFov(), yaw, pitch, SCREEN_PIXEL_SIZE.x() / (float) SCREEN_PIXEL_SIZE.y(), CommonConfigs.PROJECTOR_MAX_RANGE.get(), DUST_RAYS);
        PROJECTING.add(this);
        return this.projection;
    }

    public static void onClientBlockChanged(Level level, BlockPos pos) {
        for (var tile : PROJECTING) {
            if (tile.level == level && tile.projection != null) {
                tile.projection.onBlockChanged(pos);
            }
        }
    }

    @Override
    public boolean isPowered() {
        return getBlockState().getValue(ProjectorBlock.POWERED);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.vista.projector");
    }

    @Override
    public AABB getScreenBlocksBox() {
        return new AABB(worldPosition);
    }

    @Override
    public BlockPos getNearestScreenTile(Vec3 pos) {
        return worldPosition;
    }

    @Override
    public List<BlockPos> getPossibleCablePositions() {
        return List.of(worldPosition);
    }

    @Override
    public Vec2i getScreenPixelSize() {
        return SCREEN_PIXEL_SIZE;
    }

    @Override
    public Vec3 getSpeakerSourcePos() {
        return worldPosition.getCenter();
    }

    public static void onTick(Level world, BlockPos pos, BlockState state, ProjectorBlockEntity tv) {
        TVBlockEntity.onTick(world, pos, state, tv);

        if (world.isClientSide) {
            if (!state.getValue(ProjectorBlock.POWERED)) {
                tv.projection = null;
            }else if (tv.projection == null || world.getGameTime() % 20 == 0) {
                tv.rebuildProjection();
            }

            if (tv.projection != null) {
                RandomSource r = world.random;
                for (int i = r.nextInt(20); i > 0; i--) {
                    Vec3 p = tv.projection.getRandomPointInside(r);
                    if (p == null) continue;
                    world.addParticle(VistaMod.SUSPENDED_DUST.get(), p.x, p.y, p.z,
                            r.nextGaussian() * 0.002,
                            r.nextGaussian() * 0.002,
                            r.nextGaussian() * 0.002);
                }
            }
        }
    }

}

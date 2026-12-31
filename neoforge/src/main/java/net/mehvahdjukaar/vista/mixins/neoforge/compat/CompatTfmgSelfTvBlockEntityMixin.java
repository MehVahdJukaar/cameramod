package net.mehvahdjukaar.vista.mixins.neoforge.compat;

import com.drmangotea.tfmg.content.electricity.base.ElectricBlockValues;
import com.drmangotea.tfmg.content.electricity.base.IElectric;
import net.mehvahdjukaar.moonlight.api.misc.OptionalMixin;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@OptionalMixin(value = "com.drmangotea.tfmg.content.electricity.base.IElectric")
@Mixin(TVBlockEntity.class)
public abstract class CompatTfmgSelfTvBlockEntityMixin extends BlockEntity implements IElectric {

    @Unique
    private ElectricBlockValues vista$electricData;
    @Unique
    private int vista$screens = 1;
    @Unique
    private boolean vista$unloading;

    protected CompatTfmgSelfTvBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public ElectricBlockValues getData() {
        if (vista$electricData == null) {
            vista$electricData = new ElectricBlockValues(getBlockPos().asLong());
            vista$electricData.connectNextTick = true;
        }
        return vista$electricData;
    }

    @Override
    public BlockPos getPos() {
        return this.getBlockPos();
    }

    @Override
    public LevelAccessor getLevelAccessor() {
        return this.level;
    }

    @Override
    public void sendStuff() {
        this.setChanged();
    }

    @Override
    public boolean hasElectricitySlot(Direction direction) {
        return CommonConfigs.getPowerSource() == CommonConfigs.PowerSource.TFMG;
    }

    @Override
    public float resistance() {
        return (float) TVBlockEntity.TFMG_RESISTANCE / vista$screens;
    }

    @Override
    public int getMaxVoltage() {
        return 0;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!vista$unloading && vista$electricData != null) {
            this.onRemoved();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        vista$unloading = true;
    }

    @Inject(method = "onTick", at = @At("HEAD"))
    private static void vista$tickElectricNode(Level level, BlockPos pos, BlockState state, TVBlockEntity tv, CallbackInfo ci) {
        if (CommonConfigs.getPowerSource() != CommonConfigs.PowerSource.TFMG) return;
        var s = (CompatTfmgSelfTvBlockEntityMixin) (Object) tv;

        Vec2i size = tv.getConnectedCount();
        int screens = Math.max(1, size.x()) * Math.max(1, size.y());
        if (screens != s.vista$screens) {
            s.vista$screens = screens;
            s.updateNextTick();
        }

        s.tickElectricity();
        if (level.getGameTime() % 10 == 0) {
            s.lazyTickElectricity();
        }

        if (!level.isClientSide) {
            tv.setHasEnergy(s.getData().getVoltage() > 0 && s.canWork());
        }
    }

}

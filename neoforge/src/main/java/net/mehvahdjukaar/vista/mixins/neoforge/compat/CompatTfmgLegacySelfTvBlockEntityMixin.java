package net.mehvahdjukaar.vista.mixins.neoforge.compat;

import net.mehvahdjukaar.moonlight.api.misc.OptionalMixin;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

//cuz of course thees 2 of these with diff signatures
@OptionalMixin(value = "com.drmangotea.tfmg.content.electricity.base.IElectric")
@Mixin(TVBlockEntity.class)
public abstract class CompatTfmgLegacySelfTvBlockEntityMixin extends BlockEntity {

    protected CompatTfmgLegacySelfTvBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public long getPos() {
        return this.getBlockPos().asLong();
    }
}

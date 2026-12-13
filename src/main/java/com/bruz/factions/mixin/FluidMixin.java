package com.bruz.factions.mixin;
import com.bruz.factions.BruzFactions;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(FlowingFluid.class)
public abstract class FluidMixin {
    @Inject(method="canSpreadTo",at=@At("HEAD"),cancellable=true)
    private void bruz$boundary(BlockGetter world,BlockPos from,BlockState source,Direction direction,BlockPos to,BlockState target,FluidState state,Fluid fluid,CallbackInfoReturnable<Boolean> ci){if(world instanceof Level level&&BruzFactions.blockFluids(level,from,to))ci.setReturnValue(false);}
}

package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"rbasamoyai.createbigcannons.munitions.ShellExplosion",
    "rbasamoyai.createbigcannons.munitions.ImpactExplosion"},remap=false)
public abstract class CannonBlastMixin {
    @Inject(method="editBlock",at=@At("HEAD"),cancellable=true)
    private void bruz$transform(Level level, BlockPos pos, BlockState state, FluidState fluid, float power, CallbackInfo ci) {
        if (Integrity.protectedAt(level,pos)) ci.cancel();
    }
}

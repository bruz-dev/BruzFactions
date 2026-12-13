package com.bruz.factions.mixin;

import com.bruz.factions.BruzFactions;
import com.bruz.factions.TurtlePolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Also checks the actual block selected by CC's placement/tool fallback logic. */
@Pseudo
@Mixin(targets="dan200.computercraft.shared.turtle.core.TurtlePlayer",remap=false)
public abstract class TurtlePlayerMixin {
    @Inject(method="isBlockProtected",at=@At("HEAD"),cancellable=true,remap=false)
    private void bruz$territory(ServerLevel level,BlockPos pos,CallbackInfoReturnable<Boolean> ci){
        String action=TurtlePolicy.current();
        if(action!=null&&(!BruzFactions.universal(level,pos,action)||level.getBlockState(pos).is(BruzFactions.CLAIM.get())))ci.setReturnValue(true);
    }
}

package com.bruz.factions.mixin;
import com.bruz.factions.BruzFactions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(HopperBlockEntity.class)
public abstract class HopperMixin {
    @Inject(method="ejectItems",at=@At("HEAD"),cancellable=true)
    private static void bruz$push(Level level,BlockPos pos,HopperBlockEntity hopper,CallbackInfoReturnable<Boolean> ci){if(BruzFactions.blockAutomation(level,pos,pos.relative(hopper.getBlockState().getValue(HopperBlock.FACING))))ci.setReturnValue(false);}
    @Inject(method="suckInItems",at=@At("HEAD"),cancellable=true)
    private static void bruz$pull(Level level,Hopper hopper,CallbackInfoReturnable<Boolean> ci){if(hopper instanceof HopperBlockEntity block){BlockPos pos=block.getBlockPos();if(BruzFactions.blockAutomation(level,pos,pos.above()))ci.setReturnValue(false);}}
}

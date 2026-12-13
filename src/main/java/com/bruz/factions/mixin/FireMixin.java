package com.bruz.factions.mixin;
import com.bruz.factions.BruzFactions;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FireBlock.class)
public abstract class FireMixin {
    @Inject(method="checkBurnOut",at=@At("HEAD"),cancellable=true)
    private void bruz$burn(Level level,BlockPos pos,int chance,RandomSource random,int age,Direction face,CallbackInfo ci){
        if(level.getBlockState(pos).is(BruzFactions.CLAIM.get())||!BruzFactions.universal(level,pos,"environment.fire"))ci.cancel();
    }
    @Inject(method="getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I",at=@At("HEAD"),cancellable=true)
    private void bruz$spread(LevelReader reader,BlockPos pos,CallbackInfoReturnable<Integer> ci){
        if(reader instanceof Level level&&!BruzFactions.universal(level,pos,"environment.fire"))ci.setReturnValue(0);
    }
}

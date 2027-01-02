package com.bruz.factions.mixin;
import com.bruz.factions.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Catch generic actorless destruction in addition to NeoForge's player break event. */
@Mixin(Level.class)
public abstract class DestroyMixin {
    @Inject(method="destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",at=@At("HEAD"),cancellable=true)
    private void bruz$destroy(BlockPos pos,boolean drops,Entity actor,int recursion,CallbackInfoReturnable<Boolean> ci) {
        Level level = (Level)(Object)this;
        if (!RaidWrites.authorizedBreach(level,pos) &&
            (RaidWrites.intercept(level,pos) || !BruzFactions.mayDestroy(actor,level,pos)))
            ci.setReturnValue(false);
    }

    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At("HEAD"),cancellable=true)
    private void bruz$write(BlockPos pos, BlockState state, int flags, int recursion, CallbackInfoReturnable<Boolean> ci) {
        if (RaidWrites.intercept((Level)(Object)this,pos)) ci.setReturnValue(false);
    }
}

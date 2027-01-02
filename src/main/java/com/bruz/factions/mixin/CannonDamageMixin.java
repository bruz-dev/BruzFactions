package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.BiConsumer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="rbasamoyai.createbigcannons.base.PartialBlockDamageManager",remap=false)
public abstract class CannonDamageMixin {
    @Inject(method="damageBlock(Lnet/minecraft/core/BlockPos;FLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Ljava/util/function/BiConsumer;)Z",at=@At("HEAD"),cancellable=true)
    private void bruz$partial(BlockPos pos, float damage, BlockState block, Level level,
            BiConsumer<Level,BlockPos> destroy, CallbackInfoReturnable<Boolean> ci) {
        if (Integrity.protectedAt(level,pos)) ci.setReturnValue(false);
    }
}

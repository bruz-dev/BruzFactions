package com.bruz.factions.mixin;

import com.bruz.factions.BruzFactions;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simibubi.create.foundation.utility.BlockHelper",remap=false)
public abstract class CreateBreakMixin {
    // Intercept before the drill computes or inserts drops.
    @Inject(method="destroyBlockAs",at=@At("HEAD"),cancellable=true)
    private static void bruz$break(Level world, BlockPos pos, Player player, ItemStack tool,
            float chance, Consumer<ItemStack> drops, CallbackInfo ci) {
        if (!BruzFactions.mayDestroy(player,world,pos)) ci.cancel();
    }
}

package com.bruz.factions.mixin;

import com.bruz.factions.Movement;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Backstop for direct Sable callers outside Simulated. Always validate the full batch first. */
@Pseudo
@Mixin(targets="dev.ryanhcode.sable.api.SubLevelAssemblyHelper",remap=false)
public abstract class SableMoveMixin {
    @Inject(method="moveBlocks",at=@At("HEAD"),cancellable=true)
    private static void bruz$move(ServerLevel from, AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci) {
        ServerLevel to = transform.getLevel();
        for (BlockPos source : blocks) {
            BlockPos target = transform.apply(source);
            // New plots allocate their chunks later in moveBlocks. Check the world source on lift,
            // both ends on landing, and never assume an unknown machine belongs to the owner.
            boolean plot = Movement.onPlot(to,target);
            if (!Movement.permits(from,source,plot ? "outside.assemble" : "outside.disassemble") ||
                    (!plot && !Movement.permits(to,target,"outside.disassemble"))) {
                ci.cancel();
                return;
            }
        }
    }
}

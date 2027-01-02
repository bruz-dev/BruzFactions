package com.bruz.factions.mixin;

import com.bruz.factions.BruzFactions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simibubi.create.content.kinetics.deployer.DeployerHandler",remap=false)
public abstract class DeployerMixin {
    @Inject(method="activate",at=@At("HEAD"),cancellable=true)
    private static void bruz$activate(@Coerce Player actor, Vec3 vec, BlockPos pos, Vec3 extension,
            @Coerce Object mode, CallbackInfo ci) {
        var world = actor.level();
        if ("PUNCH".equals(((Enum<?>)mode).name())) {
            if (!BruzFactions.mayDestroy(actor,world,pos)) ci.cancel();
        } else if (!BruzFactions.universal(world,pos,"automation.interact")) ci.cancel();
    }
}

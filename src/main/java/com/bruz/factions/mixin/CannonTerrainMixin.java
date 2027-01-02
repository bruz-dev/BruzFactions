package com.bruz.factions.mixin;

import com.bruz.factions.RaidWrites;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** Only the physical penetration decision uses the SI gate. Do not veto the
 * separate terrain permission check made by a real shell explosion. */
@Pseudo
@Mixin(targets={
    "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile",
    "rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile"
},remap=false)
public abstract class CannonTerrainMixin {
    @WrapOperation(method="calculateBlockPenetration",at=@At(value="INVOKE",
        target="Lrbasamoyai/createbigcannons/munitions/ProjectileDamageHooks;canDamageTerrain(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean bruz$terrain(Level level, BlockPos pos, Operation<Boolean> original) {
        Boolean approved = RaidWrites.cannonTerrain(level,pos);
        return approved != null ? approved : original.call(level,pos);
    }
}

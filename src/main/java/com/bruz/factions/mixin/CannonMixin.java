package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import com.bruz.factions.RaidWrites;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import rbasamoyai.createbigcannons.config.CBCCfgMunitions.GriefState;
import rbasamoyai.createbigcannons.munitions.*;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile.ImpactResult;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile.ImpactResult.KinematicOutcome;

/** Wrap the virtual call, so overrides and High Speed Fix's earlier sweep share a gate. */
@Pseudo
@Mixin(targets="rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile",remap=false)
public abstract class CannonMixin {
    @WrapOperation(method="clipAndDamage", at=@At(value="INVOKE",
        target="Lrbasamoyai/createbigcannons/munitions/AbstractCannonProjectile;calculateBlockPenetration(Lrbasamoyai/createbigcannons/munitions/ProjectileContext;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Lrbasamoyai/createbigcannons/munitions/AbstractCannonProjectile$ImpactResult;"))
    private ImpactResult bruz$penetration(AbstractCannonProjectile round, ProjectileContext context,
            BlockState block, BlockHitResult hit, Operation<ImpactResult> original) {
        var pos = hit.getBlockPos();
        if (!Integrity.protectedAt(round.level(),pos)) return original.call(round,context,block,hit);
        boolean allowed = context.griefState() != GriefState.NO_DAMAGE &&
            ProjectileDamageHooks.canDamageTerrain(round.level(),pos);
        boolean breached = allowed && Integrity.cannonDebit(round,pos);
        ImpactResult result = RaidWrites.cannonCollision(round,pos,breached,
            () -> original.call(round,context,block,hit));
        // Defensive fallback for add-on overrides which ignore the native terrain
        // gate. Never let a projectile tunnel through a surviving claimed block.
        if (!round.level().getBlockState(pos).isAir() && result.kinematics() == KinematicOutcome.PENETRATE)
            return new ImpactResult(KinematicOutcome.STOP,result.shouldRemove());
        return result;
    }
}

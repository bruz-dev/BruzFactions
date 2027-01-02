package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import org.spongepowered.asm.mixin.*;

/** Honor CBC's terrain veto even for ray contacts collected ahead of Detonate. */
@Pseudo
@Mixin(targets="rbasamoyai.createbigcannons.remix.CustomExplosion$Impl",remap=false)
public abstract class CannonBlastPolicyMixin implements Integrity.BlastPolicy {
    @Shadow public abstract boolean canDamageTerrain();

    @Override public boolean bruz$allowsDamage() { return canDamageTerrain(); }
}

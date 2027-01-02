package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import org.spongepowered.asm.mixin.*;

/** CBC AT uses projectile IDs without the word autocannon. Follow the actual projectile class. */
@Pseudo
@Mixin(targets="rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile",remap=false)
public abstract class AutocannonMixin implements Integrity.Autocannon {}

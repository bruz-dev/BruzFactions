package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.tacz.guns.config.common.AmmoConfig;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** TaCZ overrides Explosion.explode, so the vanilla ray hook cannot see its
 * resistant contacts. Keep its actual rays, radius, entity damage and effects. */
@Pseudo
@Mixin(targets="com.tacz.guns.util.block.ProjectileExplosion",remap=false)
public abstract class TaczExplosionMixin implements Integrity.BlastPolicy {
    @Override public boolean bruz$allowsDamage() {
        return AmmoConfig.EXPLOSIVE_AMMO_DESTROYS_BLOCK.get();
    }

    @Unique private Boolean bruz$launcher;

    @Override public boolean bruz$siOnly() {
        if (bruz$launcher != null) return bruz$launcher;
        var source = ((Explosion)(Object)this).getDirectSourceEntity();
        bruz$launcher = source instanceof Integrity.Ammo ammo && ammo.bruz$explosive() &&
            ("tacz:m320".equals(ammo.bruz$gun()) || "tacz:rpg7".equals(ammo.bruz$gun()));
        return bruz$launcher;
    }

    @WrapOperation(method="explode",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/ExplosionDamageCalculator;getBlockExplosionResistance(Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Ljava/util/Optional;"))
    private Optional<Float> bruz$contact(ExplosionDamageCalculator calculator, Explosion explosion,
            BlockGetter world, BlockPos pos, BlockState block, FluidState fluid, Operation<Optional<Float>> original) {
        Integrity.blastContact(explosion,world,pos,block);
        return original.call(calculator,explosion,world,pos,block,fluid);
    }
}

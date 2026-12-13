package com.bruz.factions.mixin;
import com.bruz.factions.BruzFactions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.Optional;
/** Scale resistance at the calculator call site, once even for subclass calculators. */
@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Redirect(method="explode",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/ExplosionDamageCalculator;getBlockExplosionResistance(Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Ljava/util/Optional;"))
    private Optional<Float> bruz$resistance(ExplosionDamageCalculator calculator,Explosion explosion,BlockGetter world,BlockPos pos,BlockState block,FluidState fluid){Optional<Float> base=calculator.getBlockExplosionResistance(explosion,world,pos,block,fluid);if(base.isEmpty()||!(world instanceof Level level)||BruzFactions.claim(level,pos)==null||!BruzFactions.universal(level,pos,"blast.resistance"))return base;return Optional.of(base.get()*BruzFactions.blastMultiplier());}
}

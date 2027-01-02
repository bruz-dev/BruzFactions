package com.bruz.factions.mixin;

import com.bruz.factions.*;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
public abstract class ExplosionMixin implements Integrity.Blast {
    @Shadow @Final private Level level;
    @Shadow @Final private Explosion.BlockInteraction blockInteraction;
    @Unique private LongOpenHashSet bruz$positions;

    @Override public LongOpenHashSet bruz$contacts() {
        if (bruz$positions == null) bruz$positions = new LongOpenHashSet();
        return bruz$positions;
    }

    @Override public boolean bruz$damagesBlocks() {
        return blockInteraction == Explosion.BlockInteraction.DESTROY ||
            blockInteraction == Explosion.BlockInteraction.DESTROY_WITH_DECAY;
    }

    // Include resistant surfaces like obsidian, even when a ray stops before adding to getToBlow.
    // Do not change vanilla resistance, power, occlusion or the calculator's return value.
    @WrapOperation(method="explode", at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/ExplosionDamageCalculator;getBlockExplosionResistance(Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Ljava/util/Optional;"))
    private Optional<Float> bruz$contact(ExplosionDamageCalculator calculator, Explosion explosion,
            BlockGetter world, BlockPos pos, BlockState block, FluidState fluid, Operation<Optional<Float>> original) {
        if (!block.isAir() && world instanceof ServerLevel && bruz$damagesBlocks()) bruz$contacts().add(pos.asLong());
        return original.call(calculator,explosion,world,pos,block,fluid);
    }

    // Catch subclasses that skip Detonate, and late additions by other event listeners.
    @Inject(method="finalizeExplosion",at=@At("HEAD"))
    private void bruz$finalize(boolean particles, CallbackInfo ci) {
        if (level instanceof ServerLevel server && BruzFactions.active())
            Integrity.detonate(server,(Explosion)(Object)this);
    }
}

package com.bruz.factions.mixin;

import com.bruz.factions.Movement;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.AssemblyException;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Simulated 1.3.3. Check before consuming glue/entities, then include any nested Create cargo. */
@Pseudo
@Mixin(targets="dev.simulated_team.simulated.util.SimAssemblyHelper",remap=false)
public abstract class SimAssemblyMixin {
    private static final String COLLECT = "Ldev/simulated_team/simulated/util/SimAssemblyHelper;disassembleAndAddCreateContraptions(Lnet/minecraft/world/level/Level;Ldev/ryanhcode/sable/companion/math/BoundingBox3ic;Ljava/util/Collection;ZLjava/util/List;)V";

    // Validate the controller and initial target even when collection exits early or uses an empty set.
    @Inject(method="assembleFromSingleBlock", at=@At("HEAD"))
    private static void bruz$start(Level level, BlockPos first, BlockPos second, boolean a, boolean b,
            CallbackInfoReturnable<?> ci) throws AssemblyException {
        if ((first != null && !Movement.permits(level,first,"outside.assemble")) ||
            (second != null && !Movement.permits(level,second,"outside.assemble")))
            throw new AssemblyException(Component.literal("Faction territory denies assembly"));
    }

    @Inject(method="assembleFromSingleBlock",at={@At(value="INVOKE",target=COLLECT),
        @At(value="INVOKE",target=COLLECT,shift=At.Shift.AFTER)},require=2)
    private static void bruz$assemble(Level level, BlockPos first, BlockPos second, boolean a, boolean b,
            CallbackInfoReturnable<?> ci, @Local(index=6) Collection<BlockPos> positions) throws AssemblyException {
        if (!Movement.assemble(level,positions,BlockPos.ZERO))
            throw new AssemblyException(Component.literal("Faction territory denies assembly"));
    }

    @Inject(method="disassembleSubLevel",at={@At(value="INVOKE",target=COLLECT),
        @At(value="INVOKE",target=COLLECT,shift=At.Shift.AFTER)},cancellable=true,require=2)
    private static void bruz$land(Level level, SubLevel sub, BlockPos from, BlockPos to, Rotation rotation,
            boolean flag, CallbackInfo ci, @Local(index=7) AssemblyTransform transform,
            @Local(index=8) ObjectArrayList<BlockPos> positions) {
        if (!Movement.disassemble(sub.getLevel(),level,positions,transform::apply)) ci.cancel();
    }
}

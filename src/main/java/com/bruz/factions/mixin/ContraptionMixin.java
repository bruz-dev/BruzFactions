package com.bruz.factions.mixin;

import com.bruz.factions.Movement;
import com.simibubi.create.content.contraptions.*;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.simibubi.create.content.contraptions.Contraption",remap=false)
public abstract class ContraptionMixin {
    @Shadow public BlockPos anchor;
    @Shadow protected Map<BlockPos,StructureBlockInfo> blocks;

    @Inject(method="searchMovedStructure",at=@At("RETURN"),cancellable=true)
    private void bruz$collect(Level world, BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ() && !Movement.assemble(world,blocks.keySet(),anchor)) ci.setReturnValue(false);
    }

    @Inject(method="removeBlocksFromWorld",at=@At("HEAD"),cancellable=true)
    private void bruz$remove(Level world, BlockPos offset, CallbackInfo ci) {
        if (!Movement.assemble(world,blocks.keySet(),anchor.offset(offset))) {
            // Custom assemblers can skip searchMovedStructure. Do not spawn a copy of denied cargo.
            blocks.clear();
            ci.cancel();
        }
    }

    @Inject(method="addBlocksToWorld",at=@At("HEAD"),cancellable=true)
    private void bruz$place(Level world, StructureTransform transform, CallbackInfo ci) {
        if (!Movement.place(world,blocks.keySet(),transform::apply)) ci.cancel();
    }
}

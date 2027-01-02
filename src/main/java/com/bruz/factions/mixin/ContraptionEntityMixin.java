package com.bruz.factions.mixin;

import com.bruz.factions.Movement;
import com.simibubi.create.content.contraptions.*;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simibubi.create.content.contraptions.AbstractContraptionEntity",remap=false)
public abstract class ContraptionEntityMixin {
    @Shadow public abstract Contraption getContraption();
    @Shadow protected abstract StructureTransform makeStructureTransform();

    @Inject(method="disassemble",at=@At("HEAD"),cancellable=true)
    private void bruz$land(CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (entity.isAlive() && !entity.level().isClientSide && getContraption() != null &&
            !Movement.place(entity.level(),getContraption().getBlocks().keySet(),makeStructureTransform()::apply)) ci.cancel();
    }
}

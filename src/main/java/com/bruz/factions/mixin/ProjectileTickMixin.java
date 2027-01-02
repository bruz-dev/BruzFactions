package com.bruz.factions.mixin;

import com.bruz.factions.RaidWrites;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
public abstract class ProjectileTickMixin {
    @WrapOperation(method="tickNonPassenger",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;tick()V"))
    private void bruz$round(Entity entity, Operation<Void> original) {
        String mod = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace();
        if (entity instanceof Projectile || mod.equals("cbc_at") || mod.equals("ritchiesprojectilelib"))
            RaidWrites.tick(entity, () -> original.call(entity));
        else original.call(entity);
    }
}

package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.tacz.guns.entity.EntityKineticBullet",remap=false)
public abstract class TaczMixin implements Integrity.Ammo {
    @Shadow private boolean explosion;
    @Shadow public abstract ResourceLocation getAmmoId();
    @Shadow public abstract ResourceLocation getGunId();
    public String bruz$gun() { return String.valueOf(getGunId()); }
    public String bruz$ammo() { return String.valueOf(getAmmoId()); }
    public boolean bruz$explosive() { return explosion; }

    @Inject(method="onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V",
        at=@At("HEAD"))
    private void bruz$hit(BlockHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        if (hit.getType() == HitResult.Type.BLOCK) Integrity.projectile((Entity)(Object)this,hit.getBlockPos());
    }
}

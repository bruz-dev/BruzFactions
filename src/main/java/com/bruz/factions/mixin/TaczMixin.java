package com.bruz.factions.mixin;

import com.bruz.factions.Integrity;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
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
    // A face coordinate can floor into the hit block and cause every ray to
    // begin inside armour. Bias the original blast half a block outward,
    // only at a claimed block. This preserves the pack's radius and resistance/occlusion rules.
    @WrapOperation(method="onHitBlock",at=@At(value="INVOKE",
        target="Lcom/tacz/guns/util/ExplodeUtil;createExplosion(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;FFZZLnet/minecraft/world/phys/Vec3;)V"))
    private void bruz$blast(Entity owner, Entity bullet, float damage, float radius,
            boolean knockback, boolean destroy, Vec3 center, Operation<Void> original,
            @Local(argsOnly=true) BlockHitResult hit) {
        if (Integrity.protectedAt(bullet.level(),hit.getBlockPos())) {
            var face = hit.getDirection();
            center = center.add(face.getStepX()*0.5,face.getStepY()*0.5,face.getStepZ()*0.5);
        }
        original.call(owner,bullet,damage,radius,knockback,destroy,center);
    }
}

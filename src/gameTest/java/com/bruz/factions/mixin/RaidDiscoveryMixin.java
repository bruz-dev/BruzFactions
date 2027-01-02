package com.bruz.factions.mixin;

import java.lang.reflect.Method;
import java.util.Set;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforgespi.language.ModFileScanData.AnnotationData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Test source set only. NeoForge 21.1 scans method signatures before applying enabled namespaces.
 * Some add-on test signatures reference absent, optional mod classes. Keep the runtime mods loaded
 * and discover only our own tests, matching the namespace selected in the GameTest launch.
 */
@Mixin(value=GameTestHooks.class,remap=false)
public abstract class RaidDiscoveryMixin {
    @Inject(method="addGameTestMethods", at=@At("HEAD"), cancellable=true)
    private static void bruz$discover(AnnotationData data, Set<Method> methods, CallbackInfo ci) {
        if (!data.clazz().getClassName().startsWith("com.bruz.factions.")) ci.cancel();
    }
}

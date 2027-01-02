package com.bruz.factions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Scoped to synchronous projectile ticks, including custom penetration and ammo listeners.
 * Never infer building authority from the shooter or a fake player's UUID. */
public final class RaidWrites {
    private RaidWrites() {}
    private static final ThreadLocal<Entity> CURRENT = new ThreadLocal<>();

    public static void tick(Entity projectile, Runnable tick) {
        Entity old = CURRENT.get();
        CURRENT.set(projectile);
        try { tick.run(); }
        finally {
            if (old == null) CURRENT.remove();
            else CURRENT.set(old);
        }
    }

    public static boolean intercept(Level level, BlockPos pos) {
        Entity source = CURRENT.get();
        if (source == null || source.level() != level || !Integrity.protectedAt(level,pos)) return false;
        Integrity.projectile(source,pos);
        return true;
    }

    static boolean breach(ServerLevel level, BlockPos pos) {
        Entity old = CURRENT.get();
        if (old == null) return level.removeBlock(pos,false);
        CURRENT.remove();
        try { return level.removeBlock(pos,false); }
        finally { CURRENT.set(old); }
    }
}

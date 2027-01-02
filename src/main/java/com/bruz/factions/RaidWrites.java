package com.bruz.factions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Scoped to synchronous projectile ticks, including custom penetration and ammo listeners.
 * Never infer building authority from the shooter or a fake player's UUID. */
public final class RaidWrites {
    private RaidWrites() {}
    private static final ThreadLocal<Entity> CURRENT = new ThreadLocal<>();
    private record Breach(ServerLevel level, BlockPos pos) {}
    private static final ThreadLocal<Breach> BREACH = new ThreadLocal<>();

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

    /** Only a position that has already passed SI and raid policy may bypass the
     * generic destruction gate. Never grant building authority to the projectile. */
    public static boolean authorizedBreach(Level level, BlockPos pos) {
        Breach breach = BREACH.get();
        return breach != null && breach.level() == level && breach.pos().equals(pos);
    }

    private static <T> T duringBreach(ServerLevel level, BlockPos pos, Supplier<T> action) {
        Entity old = CURRENT.get();
        Breach previous = BREACH.get();
        BREACH.set(new Breach(level,pos.immutable()));
        // As with the old removeBlock breach, do not re-intercept native removal
        // or its synchronous neighbor/block-entity updates as projectile impacts.
        CURRENT.remove();
        try { return action.get(); }
        finally {
            if (previous == null) BREACH.remove();
            else BREACH.set(previous);
            if (old == null) CURRENT.remove();
            else CURRENT.set(old);
        }
    }

    static boolean breach(ServerLevel level, BlockPos pos, Entity source) {
        return duringBreach(level,pos,() -> level.destroyBlock(pos,true,source));
    }

    static void explode(ServerLevel level, BlockPos pos, BlockState state, Explosion explosion,
            BiConsumer<ItemStack,BlockPos> drops) {
        duringBreach(level,pos,() -> {
            state.onExplosionHit(level,pos,explosion,drops);
            return null;
        });
    }
}

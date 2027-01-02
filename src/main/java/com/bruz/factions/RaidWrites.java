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
    private record CannonImpact(Level level, BlockPos pos, boolean canPenetrate) {}
    private static final ThreadLocal<CannonImpact> CANNON = new ThreadLocal<>();

    /** The native penetration calculation sees a surviving SI block as unbreakable.
     * Keep this separate from the blast terrain veto: a fuze may detonate synchronously. */
    public static Boolean cannonTerrain(Level level, BlockPos pos) {
        CannonImpact hit = CANNON.get();
        return hit != null && hit.level() == level && hit.pos().equals(pos) ? hit.canPenetrate() : null;
    }

    public static <T> T cannonCollision(Entity round, BlockPos pos, boolean breached, Supplier<T> nativeImpact) {
        CannonImpact old = CANNON.get();
        CANNON.set(new CannonImpact(round.level(),pos.immutable(),breached));
        T result;
        try { result = nativeImpact.get(); }
        finally {
            if (old == null) CANNON.remove();
            else CANNON.set(old);
        }
        // Native CBC may void a penetrated cell; use the already authorized SI
        // breach instead, with normal drops. Also breach when native armour stops
        // a projectile despite its SI having reached zero.
        if (breached && !round.level().getBlockState(pos).isAir())
            breach((ServerLevel)round.level(),pos,round);
        return result;
    }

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
        if (authorizedBreach(level,pos)) return false;
        // Do not let the native penetration write bypass SI, including calls
        // outside tickNonPassenger (e.g. High Speed Fix or a direct test tick).
        if (cannonTerrain(level,pos) != null) return true;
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

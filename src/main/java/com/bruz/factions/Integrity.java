package com.bruz.factions;

import com.bruz.factions.core.RaidRules;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.LiquidBlock;
import java.util.*;
import static com.bruz.factions.BruzFactions.*;

/** All SI decisions and world writes run on the server thread. */
public final class Integrity {
    private Integrity() {}

    public interface Ammo {
        String bruz$gun();
        String bruz$ammo();
        boolean bruz$explosive();
    }

    public interface Autocannon {}

    public interface Blast {
        LongOpenHashSet bruz$contacts();
        boolean bruz$damagesBlocks();
    }

    // One round can report the same hit from its clip, event, explosion and block write.
    private static final Map<Entity,LongOpenHashSet> hits = new IdentityHashMap<>();
    static void endTick() { hits.clear(); }

    public static String describe(ServerLevel level, BlockPos pos) {
        int max = store.integrity.health(level, pos, level.getBlockState(pos));
        if (max < 0) return "SI · Indestructible";
        if (claim(level,pos) == null) return "SI · " + max + " HP (unclaimed)";
        int hp = IntegrityData.get(level).wounds.remaining(pos.asLong(),max,level.getGameTime());
        return "SI · " + hp + " / " + max + " HP";
    }

    private static String id(Entity source) {
        return source == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).toString();
    }

    private static int power(Entity source, boolean explosion, boolean cannon) {
        RaidRules rules = store.integrity.rules;
        if (source instanceof Ammo bullet)
            return rules.power(id(source), bullet.bruz$gun(), bullet.bruz$ammo(), bullet.bruz$explosive(), false);
        if (source instanceof Autocannon && id(source).startsWith("cbc_at:"))
            return rules.entities.getOrDefault(id(source),rules.damage.get("autocannon"));
        return rules.power(id(source), null, null, explosion, cannon);
    }

    /** Returns true only when SI actually opened the position. */
    private static boolean strike(ServerLevel level, BlockPos pos, Entity source, int amount) {
        if (amount <= 0 || !level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return false;
        long key = pos.asLong();
        int maximum = store.integrity.health(level, pos, state);
        if (maximum < 0) return false;
        if (source != null && !hits.computeIfAbsent(source, k -> new LongOpenHashSet()).add(key)) return false;
        IntegrityData data = IntegrityData.get(level);
        boolean breached = data.wounds.hit(key,maximum,amount,level.getGameTime());
        data.setDirty();
        if (!breached) return false;
        // No drops or second explosion callback. Preserve waterlogged fluid and anchor onRemove.
        return RaidWrites.breach(level,pos);
    }

    public static boolean protectedAt(Level level, BlockPos pos) {
        return level instanceof ServerLevel && active() && claim(level,pos) != null;
    }

    public static boolean cannon(Entity round, BlockPos pos) {
        return strike((ServerLevel)round.level(),pos,round,power(round,false,true));
    }

    public static void projectile(Entity round, BlockPos pos) {
        if (round.level() instanceof ServerLevel level && active() && claim(level,pos) != null)
            strike(level,pos,round,power(round,false,false));
    }

    private static String permission(Entity source) {
        String id = id(source);
        if (id.equals("minecraft:tnt") || id.equals("minecraft:tnt_minecart")) return "environment.tnt";
        if (id.equals("minecraft:creeper")) return "environment.creeper";
        if (id.startsWith("createbigcannons:") || id.startsWith("cbc_at:") || id.startsWith("tacz:") ||
            id.equals("minecraft:fireball") || id.equals("minecraft:wither_skull") ||
            id.equals("minecraft:end_crystal") || store.integrity.rules.entities.containsKey(id)) return null;
        return "outside.unknown_explosion";
    }

    public static void detonate(ServerLevel level, Explosion explosion) {
        Blast blast = (Blast)explosion;
        LongOpenHashSet targets = blast.bruz$contacts();
        // Keep all wilderness entries (including air used for fire placement) intact.
        explosion.getToBlow().removeIf(pos -> {
            if (claim(level,pos) == null) return false;
            targets.add(pos.asLong());
            return true;
        });
        if (!blast.bruz$damagesBlocks()) return;
        Entity source = explosion.getDirectSourceEntity();
        int amount = power(source,true,false);
        String node = permission(source);
        for (var it = targets.iterator(); it.hasNext();) {
            BlockPos p = BlockPos.of(it.nextLong());
            var c = claim(level,p);
            if (c != null && (node == null || state().universalAllowed(c,node))) strike(level,p,source,amount);
        }
        targets.clear();
    }
}

package com.bruz.factions;

import com.bruz.factions.core.IntegrityLedger;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

final class IntegrityData extends SavedData {
    private static final Factory<IntegrityData> FACTORY = new Factory<>(
        IntegrityData::new, IntegrityData::read, null);
    private static final String KEY = "bruzfactions_si";
    final IntegrityLedger wounds = new IntegrityLedger(new Long2ObjectOpenHashMap<>());

    static IntegrityData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    static void prune(ServerLevel level) {
        IntegrityData data = get(level);
        if (data.wounds.prune(level.getGameTime(), 512) > 0) data.setDirty();
    }

    private static IntegrityData read(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.getInt("version") != 1 || !tag.contains("hits", 12))
            throw new IllegalArgumentException("Unknown BruzFactions SI data format");
        IntegrityData data = new IntegrityData();
        data.wounds.restore(tag.getLongArray("hits"));
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("version", 1);
        tag.putLongArray("hits", wounds.snapshot());
        return tag;
    }
}

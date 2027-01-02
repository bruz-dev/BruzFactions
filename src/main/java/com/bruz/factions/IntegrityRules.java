package com.bruz.factions;

import com.bruz.factions.core.RaidRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

final class IntegrityRules {
    final RaidRules rules;
    private final Map<TagKey<Block>,Integer> tags = new LinkedHashMap<>();
    private final Map<ResourceLocation,Integer> overrides = new HashMap<>();

    IntegrityRules(RaidRules rules) {
        rules.validate();
        this.rules = rules;
        rules.tags.forEach((id,hp) -> tags.put(TagKey.create(Registries.BLOCK, ResourceLocation.parse(id)), hp));
        rules.blocks.forEach((id,hp) -> overrides.put(ResourceLocation.parse(id), hp));
    }

    int health(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.BEDROCK) || state.getDestroySpeed(level,pos) < 0) return -1;
        Integer exact = overrides.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (exact != null) return exact;
        for (var entry : tags.entrySet()) if (state.is(entry.getKey())) return entry.getValue();
        return rules.defaultHealth;
    }
}

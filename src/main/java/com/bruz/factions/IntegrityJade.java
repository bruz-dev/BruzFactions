package com.bruz.factions;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class IntegrityJade implements IWailaPlugin {
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(BruzFactions.ID,"integrity");
    private static final String KEY = UID.toString();

    @Override public void register(IWailaCommonRegistration registry) {
        registry.registerBlockDataProvider(new Server(), Block.class);
    }

    @Override public void registerClient(IWailaClientRegistration registry) {
        registry.registerBlockComponent(new Client(), Block.class);
    }

    private static final class Server implements IServerDataProvider<BlockAccessor> {
        @Override public ResourceLocation getUid() { return UID; }
        @Override public void appendServerData(CompoundTag data, BlockAccessor view) {
            if (BruzFactions.active() && view.getLevel() instanceof ServerLevel level && level.hasChunkAt(view.getPosition()))
                data.putString(KEY, Integrity.describe(level, view.getPosition()));
        }
    }

    private static final class Client implements IBlockComponentProvider {
        @Override public ResourceLocation getUid() { return UID; }
        @Override public void appendTooltip(ITooltip tip, BlockAccessor view, IPluginConfig config) {
            CompoundTag data = view.getServerData();
            if (data.contains(KEY)) tip.add(Component.literal(data.getString(KEY)));
        }
    }
}

package com.bruz.factions;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** All mutable state lives on the server thread. Only surface math runs on the worker. */
public final class TerritoryAtlas {
    public static final int SIZE = SurfaceSampler.SIZE;
    private static final int MAX_TILE = 30_000_000 / (SIZE * 16);
    public static Consumer<Tile> receive = tile -> {};

    public record Request(ResourceLocation dimension, int x, int z) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BruzFactions.ID, "atlas_request"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Request::dimension, ByteBufCodecs.INT, Request::x,
                ByteBufCodecs.INT, Request::z, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Tile(Request key, byte[] cells) implements CustomPacketPayload {
        static final Type<Tile> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BruzFactions.ID, "atlas_tile"));
        static final StreamCodec<RegistryFriendlyByteBuf, Tile> CODEC = StreamCodec.composite(
                Request.CODEC, Tile::key, ByteBufCodecs.byteArray(SIZE * SIZE), Tile::cells, Tile::new);
        @Override public Type<Tile> type() { return TYPE; }
    }

    private static final Map<ResourceLocation, SurfaceSampler> sources = new HashMap<>();
    private static final Map<UUID, Integer> lastTick = new HashMap<>();
    private static final Map<Request, Tile> cache = new LinkedHashMap<>(128, .75f, true);
    private static final Map<Request, Set<UUID>> pending = new HashMap<>();
    private static ExecutorService worker;

    static void advertise(ServerPlayer player, Map<String, String> settings) {
        for (var level : player.getServer().getAllLevels()) {
            var generator = level.getChunkSource().getGenerator();
            if (!generator.getClass().getName().equals("dev.bruz.terrain.StrategicGenerator")) continue;
            var dimension = level.dimension().location();
            if (!sources.containsKey(dimension)) {
                try {
                    sources.put(dimension, new SurfaceSampler(generator));
                } catch (ReflectiveOperationException | RuntimeException error) {
                    disable(dimension, error);
                }
            }
            if (sources.get(dimension) != null) settings.put("atlas." + dimension, "1");
        }
    }

    private static void disable(ResourceLocation dimension, Throwable error) {
        sources.put(dimension, null);
        BruzFactions.LOGGER.warn("Disabling territory terrain for {}", dimension, error);
    }

    static void request(ServerPlayer player, Request key) {
        var source = sources.get(key.dimension);
        if (source == null || Math.abs((long) key.x) > MAX_TILE || Math.abs((long) key.z) > MAX_TILE) return;
        var server = player.getServer();
        UUID id = player.getUUID();
        int tick = server.getTickCount();
        if (lastTick.getOrDefault(id, -1) == tick) return;
        lastTick.put(id, tick);
        if (BruzFactions.state().factionOf(id.toString()) == null) return;
        Tile hit = cache.get(key);
        if (hit != null) {
            PacketDistributor.sendToPlayer(player, hit);
            return;
        }
        var waiting = pending.get(key);
        if (waiting != null) {
            waiting.add(id);
            return;
        }
        if (pending.size() >= 32) return; // Clients retry only while the tile remains visible.
        pending.put(key, new HashSet<>(Set.of(id)));
        if (worker == null) worker = Executors.newSingleThreadExecutor(Thread.ofPlatform()
                .daemon().name("BruzFactions atlas").priority(Thread.MIN_PRIORITY).factory());
        worker.execute(() -> {
            try {
                Tile tile = new Tile(key, source.tile(key.x, key.z));
                server.execute(() -> {
                    if (sources.get(key.dimension) != source) return;
                    cache.put(key, tile);
                    if (cache.size() > 512) cache.remove(cache.keySet().iterator().next());
                    for (UUID viewer : pending.remove(key)) {
                        var target = server.getPlayerList().getPlayer(viewer);
                        if (target != null) PacketDistributor.sendToPlayer(target, tile);
                    }
                });
            } catch (Throwable error) {
                if (error instanceof VirtualMachineError fatal) throw fatal;
                server.execute(() -> {
                    if (sources.get(key.dimension) == source) {
                        disable(key.dimension, error);
                        pending.keySet().removeIf(k -> k.dimension.equals(key.dimension));
                    }
                });
            }
        });
    }

    static void forget(UUID id) { lastTick.remove(id); }

    static void clear() {
        if (worker != null) worker.shutdownNow();
        worker = null;
        sources.clear();
        lastTick.clear();
        cache.clear();
        pending.clear();
    }
}

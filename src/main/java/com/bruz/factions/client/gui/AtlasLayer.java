package com.bruz.factions.client.gui;

import com.bruz.factions.TerritoryAtlas.Request;
import com.bruz.factions.TerritoryAtlas.Tile;
import static com.bruz.factions.TerritoryAtlas.SIZE;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/** Screen-local cache. A stationary, complete viewport costs one textured quad. */
final class AtlasLayer {
    private final LinkedHashMap<Request, byte[]> tiles = new LinkedHashMap<>(64, .75f, true);
    private final Map<Request, Long> outstanding = new HashMap<>();
    private final List<Request> visible = new ArrayList<>();
    private ResourceLocation dimension, textureId;
    private DynamicTexture texture;
    private int left, top, width, height, cell;
    private boolean dirty, missing;
    private long nextRequest;

    void accept(Tile tile) {
        if (tile.cells().length != SIZE * SIZE || outstanding.remove(tile.key()) == null) return;
        tiles.put(tile.key(), tile.cells());
        if (tiles.size() > 96) tiles.pollFirstEntry();
        dirty |= visible.contains(tile.key());
    }

    void release() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(textureId);
        texture = null;
    }

    void draw(GuiGraphics g, String world, int x, int y, int w, int h, int cx, int cz, int scale) {
        int l = cx * scale - w / 2 + scale / 2;
        int t = cz * scale - h / 2 + scale / 2;
        if (texture == null || width != w || height != h || cell != scale || left != l || top != t
                || !world.equals(dimension.toString())) {
            if (texture == null || width != w || height != h) {
                release();
                texture = new DynamicTexture(w, h, false);
                textureId = Minecraft.getInstance().getTextureManager().register("bruzfactions_atlas", texture);
            }
            dimension = ResourceLocation.parse(world);
            width = w;
            height = h;
            cell = scale;
            left = l;
            top = t;
            visible.clear();
            int span = SIZE * scale;
            for (int tz = Math.floorDiv(t, span); tz <= Math.floorDiv(t + h - 1, span); tz++)
                for (int tx = Math.floorDiv(l, span); tx <= Math.floorDiv(l + w - 1, span); tx++)
                    visible.add(new Request(dimension, tx, tz));
            visible.sort(Comparator.comparingInt(k -> Math.abs(k.x() * SIZE + SIZE/2 - cx)
                    + Math.abs(k.z() * SIZE + SIZE/2 - cz)));
            outstanding.keySet().retainAll(visible);
            dirty = true;
        }
        if (dirty) {
            bake();
            dirty = false;
        }
        long now = System.nanoTime();
        if (missing && now >= nextRequest) {
            nextRequest = now + 50_000_000L;
            for (Request key : visible) {
                if (tiles.get(key) != null || now < outstanding.getOrDefault(key, Long.MIN_VALUE)) continue;
                outstanding.put(key, now + 2_000_000_000L);
                PacketDistributor.sendToServer(key);
                break;
            }
        }
        g.blit(textureId, x, y, 0f, 0f, w, h, w, h);
    }

    private static final int[] PAPER = {0xcab786,0x8c9969,0xe0bc78,0xaa9880,0x658e92,0x77a3a2,0xe3cf99,0xa4775c};
    // Seven-pixel pen strokes, indexed by surface type.
    private static final int[][] INK = {
        {0,0,0,0,42,20,0}, {8,28,8,28,62,8,8}, {0,0,12,18,33,0,0},
        {8,20,20,42,73,65,0}, {0,0,34,85,8,0,0}, {0,0,0,28,0,0,0},
        {0,0,4,0,32,2,0}, {20,8,0,28,34,65,0}
    };

    private boolean water(Request key, byte[] data, int x, int z) {
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) {
            data = tiles.get(new Request(dimension, key.x() + Math.floorDiv(x, SIZE),
                    key.z() + Math.floorDiv(z, SIZE)));
            if (data == null) return true;
            x = Math.floorMod(x, SIZE);
            z = Math.floorMod(z, SIZE);
        }
        int kind = data[z * SIZE + x] & 7;
        return kind == 4 || kind == 5;
    }

    private void bake() {
        var image = texture.getPixels();
        missing = false;
        image.fillRect(0, 0, width, height, 0xff272618);
        for (Request key : visible) {
            byte[] data = tiles.get(key);
            if (data == null) { missing = true; continue; }
            int ox = key.x() * SIZE * cell - left, oz = key.z() * SIZE * cell - top;
            for (int z = Math.max(0, -oz / cell); z < SIZE && oz + z * cell < height; z++) {
                for (int x = Math.max(0, -ox / cell); x < SIZE && ox + x * cell < width; x++) {
                    int sample = data[z * SIZE + x] & 255, kind = sample & 7;
                    int px = ox + x * cell, py = oz + z * cell;
                    int hash = (key.x()*SIZE+x)*73428767 ^ (key.z()*SIZE+z)*912931;
                    hash ^= hash >>> 16;
                    int shade = Math.clamp(((sample >>> 3) - 10) * 2, -16, 24) + (hash & 7) - 3;
                    int rgb = PAPER[kind] + shade * 0x010101;
                    int abgr = 0xff000000 | ((rgb & 255) << 16) | (rgb & 0xff00) | (rgb >>> 16);
                    int x0 = Math.max(0, px), y0 = Math.max(0, py);
                    image.fillRect(x0, y0, Math.min(width, px + cell) - x0, Math.min(height, py + cell) - y0, abgr);
                    if (cell >= 4 && (kind == 4 || kind == 5)) {
                        int right = Math.min(width, px + cell), bottom = Math.min(height, py + cell);
                        int coast = 0xff414837;
                        if (px >= 0 && !water(key, data, x-1, z)) image.fillRect(px, y0, 1, bottom-y0, coast);
                        if (py >= 0 && !water(key, data, x, z-1)) image.fillRect(x0, py, right-x0, 1, coast);
                        if (px+cell <= width && !water(key, data, x+1, z)) image.fillRect(right-1, y0, 1, bottom-y0, coast);
                        if (py+cell <= height && !water(key, data, x, z+1)) image.fillRect(x0, bottom-1, right-x0, 1, coast);
                    }
                    if (cell < 7 || ((kind != 1 && kind != 3 && kind != 7) && (hash & 24) != 0)) continue;
                    int unit = Math.max(1, cell / 10);
                    int start = (cell - 7 * unit) / 2;
                    for (int j = 0; j < 7 * unit; j++) {
                        int v = py + start + j;
                        if (v < 0 || v >= height) continue;
                        int row = INK[kind][j / unit];
                        for (int i = 0; i < 7 * unit; i++) {
                            int u = px + start + i;
                            if (u >= 0 && u < width && (row & (64 >> (i / unit))) != 0)
                                image.setPixelRGBA(u, v, kind == 4 || kind == 5 ? 0xffc1d8db : 0xff304354);
                        }
                    }
                }
            }
        }
        texture.upload();
    }
}

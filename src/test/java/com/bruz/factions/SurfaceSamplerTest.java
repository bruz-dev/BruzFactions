package com.bruz.factions;

/** Run directly with Java 21 alongside SurfaceSampler, without Minecraft or BruzTerrain. */
public final class SurfaceSamplerTest {
    public enum Land { PLAINS, FOREST, DESERT, MOUNTAIN, OCEAN, RIVER, BEACH, VOLCANIC }
    public record Column(int height, Land land) {}
    public static final class Model {
        int calls;
        public Column column(int x, int z) {
            if (x != -512 + (calls % 32) * 16 + 8 || z != 512 + (calls / 32) * 16 + 8)
                throw new AssertionError("Misaligned sample at " + x + ", " + z);
            int i = calls++;
            return new Column(i - 64, Land.values()[i % 8]);
        }
    }
    public record Generator(Model terrain) {}

    public static void main(String[] args) throws Throwable {
        Model model = new Model();
        byte[] tile = new SurfaceSampler(new Generator(model)).tile(-1, 1);
        if (tile.length != 1024 || model.calls != 1024) throw new AssertionError("Unexpected tile size");
        for (int i = 0; i < tile.length; i++) {
            if ((tile[i] & 7) != i % 8 || ((tile[i] & 255) >>> 3) != Math.clamp((i - 64) / 8, 0, 31))
                throw new AssertionError("Bad sample " + i);
        }
    }
}

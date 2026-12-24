package com.bruz.factions;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Optional BruzTerrain bridge. Bind once, then only visit its immutable surface model. */
final class SurfaceSampler {
    static final int SIZE = 32;
    private final MethodHandle column, land, height;

    SurfaceSampler(Object generator) throws ReflectiveOperationException {
        Object terrain = generator.getClass().getMethod("terrain").invoke(generator);
        Class<?> model = terrain.getClass();
        var lookup = MethodHandles.publicLookup();
        var sample = model.getMethod("column", int.class, int.class);
        var result = sample.getReturnType();
        column = lookup.unreflect(sample).bindTo(terrain)
                .asType(MethodType.methodType(Object.class, int.class, int.class));
        land = lookup.unreflect(result.getMethod("land")).asType(MethodType.methodType(Enum.class, Object.class));
        height = lookup.unreflect(result.getMethod("height")).asType(MethodType.methodType(int.class, Object.class));
    }

    byte[] tile(int tx, int tz) throws Throwable {
        byte[] data = new byte[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                Object c = column.invokeExact((tx * SIZE + x) * 16 + 8, (tz * SIZE + z) * 16 + 8);
                Enum<?> kind = (Enum<?>) land.invokeExact(c);
                int y = (int) height.invokeExact(c);
                int type = switch (kind.name()) {
                    case "FOREST" -> 1;
                    case "DESERT" -> 2;
                    case "MOUNTAIN" -> 3;
                    case "OCEAN" -> 4;
                    case "RIVER" -> 5;
                    case "BEACH" -> 6;
                    case "VOLCANIC" -> 7;
                    default -> 0;
                };
                data[z * SIZE + x] = (byte) (type | (Math.clamp(y / 8, 0, 31) << 3));
            }
        }
        return data;
    }
}

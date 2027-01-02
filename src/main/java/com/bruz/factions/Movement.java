package com.bruz.factions;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import java.util.function.UnaryOperator;
import static com.bruz.factions.BruzFactions.*;

/** Anonymous machinery gets only the territory's explicit outside permissions. */
public final class Movement {
    private Movement() {}
    private static final boolean SABLE = ModList.get().isLoaded("sable");

    public static boolean onPlot(Level level, BlockPos pos) {
        return SABLE && level instanceof ServerLevel && SableProjection.onPlot(level,pos);
    }

    public static BlockPos world(Level level, BlockPos pos) {
        return SABLE && level instanceof ServerLevel ? SableProjection.world(level,pos) : pos;
    }

    // Isolate optional linkage. Project for policy only. World I/O still addresses the actual plot block.
    private static final class SableProjection {
        static boolean onPlot(Level level, BlockPos pos) {
            return dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos) != null;
        }
        static BlockPos world(Level level, BlockPos pos) {
            var helper = dev.ryanhcode.sable.Sable.HELPER;
            if (helper.getContaining(level,pos) == null) return pos;
            return BlockPos.containing(helper.projectOutOfSubLevel(level,pos.getCenter()));
        }
    }

    public static boolean permits(Level level, BlockPos pos, String action) {
        if (!(level instanceof ServerLevel) || !active()) return true;
        return level.hasChunkAt(pos) && !isAnchor(level.getBlockState(pos)) && universal(level,pos,action);
    }

    public static boolean assemble(Level level, Iterable<BlockPos> positions, BlockPos origin) {
        for (BlockPos p : positions)
            if (!permits(level,p.offset(origin),"outside.assemble")) return false;
        return true;
    }

    public static boolean place(Level level, Iterable<BlockPos> positions, UnaryOperator<BlockPos> transform) {
        for (BlockPos p : positions)
            if (!permits(level,transform.apply(p),"outside.disassemble")) return false;
        return true;
    }

    public static boolean disassemble(Level from, Level to, Iterable<BlockPos> positions, UnaryOperator<BlockPos> transform) {
        for (BlockPos p : positions)
            if (!permits(from,p,"outside.disassemble") || !permits(to,transform.apply(p),"outside.disassemble")) return false;
        return true;
    }
}

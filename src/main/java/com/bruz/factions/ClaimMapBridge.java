package com.bruz.factions;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
/** No JourneyMap class references: optional integration is loaded by JourneyMap itself. */
public final class ClaimMapBridge {
    static Consumer<MinecraftServer> sync=s->{};
    static boolean available;
    static Consumer<UUID> invalidate=id->{};
    static Runnable reset=()->{};
    static final Set<UUID> disabled=new HashSet<>();
    static void clear(){disabled.clear();reset.run();}
}

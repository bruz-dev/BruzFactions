package com.bruz.factions;

import com.bruz.factions.core.State;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.*;
import java.util.*;

@Mod(BruzFactions.ID)
public final class BruzFactions {
    public static final String ID="bruzfactions";
    public static final org.slf4j.Logger LOGGER=LogUtils.getLogger();
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    public static final DeferredBlock<Block> CLAIM=BLOCKS.register("claimblock",()->new Anchor(BlockBehaviour.Properties.of().strength(3f,6f).sound(SoundType.METAL).requiresCorrectToolForDrops().lightLevel(s->8).pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> CLAIM_ITEM=ITEMS.registerSimpleBlockItem("claimblock",CLAIM);
    public static final DeferredBlock<Block> LARGE_CLAIM=BLOCKS.register("large_claimblock",()->new Anchor(BlockBehaviour.Properties.of().strength(3f,6f).sound(SoundType.METAL).requiresCorrectToolForDrops().lightLevel(s->8).pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> LARGE_CLAIM_ITEM=ITEMS.registerSimpleBlockItem("large_claimblock",LARGE_CLAIM);
    public static final DeferredItem<Item> METER=ITEMS.registerSimpleItem("integrity_meter",new Item.Properties().stacksTo(1));
    public static boolean isAnchor(BlockState state){return state.is(CLAIM.get())||state.is(LARGE_CLAIM.get());}
    public static boolean matchesAnchor(BlockState state,State.Claim c){return state.is(c.radius==2?LARGE_CLAIM.get():CLAIM.get());}
    // A bounded cache of real-player protection results; never caches fake-player or turtle rules.
    private record AccessKey(State.Claim claim,UUID actor,String node){}
    private static final Map<AccessKey,Boolean> accessCache=new HashMap<>();
    static boolean authorizedAnchorRemoval;
    static Store store; static MinecraftServer server; static final Set<UUID> bypass=new HashSet<>(), chat=new HashSet<>(), debug=new HashSet<>();
    public BruzFactions(IEventBus modBus){BLOCKS.register(modBus);ITEMS.register(modBus);modBus.addListener(this::creative);modBus.addListener(GuiNetwork::register);var bus=NeoForge.EVENT_BUS;bus.addListener(this::starting);bus.addListener(this::stopping);bus.addListener(this::stopped);bus.addListener(this::tick);bus.addListener(this::save);bus.register(Protection.class);bus.register(FactionCommands.class);}
    void creative(BuildCreativeModeTabContentsEvent e){if(e.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)){e.accept(CLAIM_ITEM.get());e.accept(LARGE_CLAIM_ITEM.get());e.accept(METER.get());}}
    void starting(ServerStartingEvent e){
        server=e.getServer();
        store=new Store(server);
        var modList=net.neoforged.fml.ModList.get();
        var version=modList.getModContainerById(ID).map(c->c.getModInfo().getVersion().toString()).orElse("unknown");
        LOGGER.info("BruzFactions {} using native SI raid adapters (TaCZ loaded: {}, CBC loaded: {})",
            version,modList.isLoaded("tacz"),modList.isLoaded("createbigcannons"));
    }
    void stopping(ServerStoppingEvent e){if(store!=null)try{store.close();}catch(Exception ex){LOGGER.error("BruzFactions final save failed",ex);}}
    void stopped(ServerStoppedEvent e){accessCache.clear();store=null;server=null;bypass.clear();chat.clear();debug.clear();Protection.clear();Integrity.endTick();FactionCommands.clear();GuiNetwork.clear();}
    void save(LevelEvent.Save e){if(e.getLevel() instanceof ServerLevel l&&l.dimension()==Level.OVERWORLD)flush();}
    void tick(ServerTickEvent.Post e){if(store==null)return;if(e.getServer().getTickCount()%20==0)e.getServer().getAllLevels().forEach(IntegrityData::prune);accessCache.clear();Protection.tick(e.getServer());Integrity.endTick();if(e.getServer().getTickCount()%200==0)try{store.savePeriodic();}catch(Exception ex){LOGGER.error("BruzFactions periodic save failed; will retry",ex);}}
    static void flush(){if(store!=null)try{store.save();}catch(Exception e){LOGGER.error("BruzFactions save failed; state remains dirty",e);}}
    public static State state(){if(store==null)throw new IllegalStateException("Faction data unavailable");return store.state;}
    public static String dim(Level l){return l.dimension().location().toString();}
    public static State.Claim claim(Level l,BlockPos p){if(store==null||!(l instanceof ServerLevel))return null;
        var world=Movement.world(l,p);
        return store.state.claim(dim(l),world.getX()>>4,world.getZ()>>4);}
    public static boolean active(){return store!=null;}
    public static boolean boundary(Level l,BlockPos a,BlockPos b){if(!(l instanceof ServerLevel)||store==null)return false;var x=claim(l,a);var y=claim(l,b);return !Objects.equals(x==null?null:x.faction,y==null?null:y.faction);}
    public static boolean universal(Level l,BlockPos p,String node){
        var c=claim(l,p);return c==null||state().universalAllowed(c,node);
    }
    public static boolean blockAutomation(Level l,BlockPos a,BlockPos b){
        return !universal(l,a,"environment.hopper")||!universal(l,b,"environment.hopper");
    }
    public static boolean blockPiston(Level l,BlockPos a,BlockPos b){
        return !universal(l,a,"environment.piston")||!universal(l,b,"environment.piston");
    }
    public static boolean blockFluids(Level l,BlockPos a,BlockPos b){
        return !universal(l,a,"environment.fluid")||!universal(l,b,"environment.fluid");
    }
    public static boolean allowed(Entity actor,Level l,BlockPos p,String node){var c=claim(l,p);if(c==null)return true;String turtle=TurtlePolicy.current();
        if(turtle!=null)return TurtlePolicy.permits(l,p,node);
        if(actor instanceof net.neoforged.neoforge.common.util.FakePlayer||actor==null){
            String automation=switch(node){case "block.break"->"automation.break";case "block.place"->"automation.place";case "container.insert","container.extract"->"automation.transfer";default->"automation.interact";};
            return universal(l,p,automation);
        }
        if(actor instanceof net.minecraft.world.entity.Mob)return universal(l,p,"environment.mob_griefing");
        if(actor instanceof ServerPlayer sp&&sp.hasPermissions(2)&&bypass.contains(sp.getUUID()))return true;if(!(actor instanceof ServerPlayer))return state().decision(state().factions.get(c.faction),c,actor.getUUID().toString(),node,false).allowed();
        var key=new AccessKey(c,actor.getUUID(),node);Boolean hit=accessCache.get(key);if(hit!=null)return hit;
        boolean result=state().decision(state().factions.get(c.faction),c,actor.getUUID().toString(),node,false).allowed();if(accessCache.size()<16384)accessCache.put(key,result);return result;}
    public static boolean mayDestroy(Entity actor,Level l,BlockPos p){
        var c=claim(l,p);if(c==null)return true;if(authorizedAnchorRemoval&&isAnchor(l.getBlockState(p)))return true;
        if(isAnchor(l.getBlockState(p)))return TurtlePolicy.current()==null&&!(actor instanceof net.neoforged.neoforge.common.util.FakePlayer)&&actor instanceof ServerPlayer sp&&(sp.hasPermissions(2)&&bypass.contains(sp.getUUID())||state().decision(state().factions.get(c.faction),null,sp.getUUID().toString(),"claim.remove",false).allowed());
        if(TurtlePolicy.current()!=null)return TurtlePolicy.permits(l,p,"block.break");
        if(actor==null||actor instanceof net.neoforged.neoforge.common.util.FakePlayer)return universal(l,p,"automation.break");
        if(!(actor instanceof Player))return universal(l,p,"environment.mob_griefing");
        return allowed(actor,l,p,"block.break");
    }
    static void tell(Player p,String s){p.displayClientMessage(Component.literal("[Factions] "+s),false);}
    public static void changed(String f,String actor,String category,String msg){state().log(f,actor,category,msg);store.dirty();accessCache.clear();FactionCommands.revision++;}
    public static final class Anchor extends Block {
        public Anchor(BlockBehaviour.Properties p){super(p);}
        @Override protected void onRemove(BlockState old,Level l,BlockPos pos,BlockState next,boolean moving){if(!old.is(next.getBlock())&&l instanceof ServerLevel&&store!=null){Protection.pending.add(new Protection.Pending((ServerLevel)l,pos.immutable()));}super.onRemove(old,l,pos,next,moving);}
    }
}

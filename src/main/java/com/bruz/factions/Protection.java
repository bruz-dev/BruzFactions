package com.bruz.factions;

import com.bruz.factions.core.State;
import net.minecraft.core.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.*;
import java.util.*;
import static com.bruz.factions.BruzFactions.*;

public final class Protection {
    record Pending(ServerLevel level,BlockPos pos){}
    static final List<Pending> pending=new ArrayList<>();
    record Origin(ServerLevel level,BlockPos pos,int tick){}
    record MenuOrigin(AbstractContainerMenu menu,Origin origin){}
    static final Map<UUID,Origin> interactions=new HashMap<>();
    static final Map<UUID,MenuOrigin> menus=new HashMap<>();
    static final Map<UUID,Long> lastDenial=new HashMap<>();
    static void clear(){pending.clear();lastDenial.clear();interactions.clear();menus.clear();}
    static void deny(Player p,String msg){long now=System.currentTimeMillis();if(now-lastDenial.getOrDefault(p.getUUID(),0L)>1000){lastDenial.put(p.getUUID(),now);tell(p,msg+(debug.contains(p.getUUID())?" ["+dim(p.level())+" "+p.blockPosition()+"]":""));}}
    static boolean admin(Player p){return p instanceof ServerPlayer sp&&sp.hasPermissions(2)&&bypass.contains(p.getUUID());}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void place(BlockEvent.EntityPlaceEvent e){if(!(e.getLevel() instanceof ServerLevel l)||!active())return;Entity actor=e.getEntity();BlockPos p=e.getPos();
        if(e instanceof BlockEvent.EntityMultiPlaceEvent multi){for(var s:multi.getReplacedBlockSnapshots())if(!allowed(actor,l,s.getPos(),"block.place")||l.getBlockState(s.getPos()).is(CLAIM.get())){e.setCanceled(true);return;}}
        if(!allowed(actor,l,p,"block.place")||l.getBlockState(p).getBlock() instanceof TntBlock&&!allowed(actor,l,p,"explosive.place")){e.setCanceled(true);if(actor instanceof Player pl)deny(pl,"You cannot place blocks here.");return;}
        if(l.getBlockState(p).is(CLAIM.get())){try{State.require(actor instanceof ServerPlayer && !(actor instanceof net.neoforged.neoforge.common.util.FakePlayer),"A real faction member must place a claim block.");String id=actor.getUUID().toString();var f=state().own(id);State.require(state().decision(f,null,id,"claim.create",false).allowed(),"Missing claim.create");var c=state().addClaim(f,dim(l),p.getX(),p.getY(),p.getZ(),store.config.claimLimit);pending.add(new Pending(l,p.immutable()));changed(f.id,id,"claims","Claimed "+c.ref());tell((Player)actor,"Claimed "+c.ref()+" for "+f.name);}catch(IllegalArgumentException ex){e.setCanceled(true);if(actor instanceof Player pl)deny(pl,ex.getMessage());}}
    }
    @SubscribeEvent
    public static void breaking(BlockEvent.BreakEvent e){if(!(e.getLevel() instanceof ServerLevel l)||!active())return;Player p=e.getPlayer();var c=claim(l,e.getPos());if(c==null)return;boolean ok=allowed(p,l,e.getPos(),"block.break");if(l.getBlockState(e.getPos()).is(CLAIM.get()))ok=TurtlePolicy.current()==null&&!(p instanceof net.neoforged.neoforge.common.util.FakePlayer)&&(admin(p)||state().decision(state().factions.get(c.faction),null,p.getUUID().toString(),"claim.remove",false).allowed());if(!ok){e.setCanceled(true);deny(p,"You cannot break this block.");}}
    @SubscribeEvent
    public static void interact(PlayerInteractEvent.RightClickBlock e){if(!(e.getLevel() instanceof ServerLevel l)||!active())return;var p=e.getPos();var player=e.getEntity();var b=l.getBlockState(p).getBlock();var item=e.getItemStack().getItem();String path=BuiltInRegistries.ITEM.getKey(item).getPath();String blockPath=BuiltInRegistries.BLOCK.getKey(b).getPath();String n;
        if(b instanceof DoorBlock)n="access.door";else if(b instanceof TrapDoorBlock)n="access.trapdoor";else if(b instanceof FenceGateBlock)n="access.gate";else if(b instanceof ButtonBlock)n="access.button";else if(b instanceof LeverBlock)n="access.lever";else if(b instanceof BedBlock)n="access.bed";else if(l.getBlockEntity(p) instanceof Container || l.getBlockEntity(p) instanceof MenuProvider)n="container.open";else if(BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("computercraft"))n="computer.use";else if(l.getBlockEntity(p)!=null)n="machine.use";else n="block.modify";
        // A block item uses the actual placement event; deny the clicked interaction if it is a functional block.
        boolean plainPlacement=item instanceof BlockItem && n.equals("block.modify") && !blockPath.contains("tnt");
        boolean ok=plainPlacement||allowed(player,l,p,n);
        if(path.contains("wrench"))ok&=allowed(player,l,p,"machine.wrench")&&allowed(player,l,p,"machine.configure")&&allowed(player,l,p,"block.modify");
        if(item instanceof BucketItem)ok&=allowed(player,l,p,"fluid.pickup")&&allowed(player,l,p.relative(e.getFace()),"fluid.place");
        if(item==Items.FLINT_AND_STEEL||item==Items.FIRE_CHARGE)ok&=allowed(player,l,p,"explosive.ignite")&&allowed(player,l,p.relative(e.getFace()),"explosive.ignite");
        if(item instanceof BlockItem bi&&bi.getBlock() instanceof TntBlock)ok&=allowed(player,l,p.relative(e.getFace()),"explosive.place");
        if(!ok){e.setCanceled(true);e.setCancellationResult(InteractionResult.FAIL);deny(player,"You cannot interact here ("+n+").");}else if(player instanceof ServerPlayer && l.getBlockEntity(p)!=null)interactions.put(player.getUUID(),new Origin(l,p.immutable(),l.getServer().getTickCount()));
    }
    @SubscribeEvent public static void menuOpen(PlayerContainerEvent.Open e){if(!(e.getEntity() instanceof ServerPlayer p))return;Origin o=interactions.remove(p.getUUID());menus.remove(p.getUUID());if(o!=null&&o.tick==p.getServer().getTickCount())menus.put(p.getUUID(),new MenuOrigin(e.getContainer(),o));}
    @SubscribeEvent public static void menuClose(PlayerContainerEvent.Close e){menus.remove(e.getEntity().getUUID());}
    public static boolean menuAllowed(ServerPlayer p,AbstractContainerMenu menu,boolean insert,boolean extract){MenuOrigin tracked=menus.get(p.getUUID());if(tracked==null||tracked.menu!=menu)return true;Origin o=tracked.origin;return allowed(p,o.level,o.pos,"container.open")&&(!insert||allowed(p,o.level,o.pos,"container.insert"))&&(!extract||allowed(p,o.level,o.pos,"container.extract"));}
    @SubscribeEvent public static void entity(PlayerInteractEvent.EntityInteract e){if(e.getLevel() instanceof ServerLevel l&&!allowed(e.getEntity(),l,e.getTarget().blockPosition(),"entity.interact"))e.setCanceled(true);}
    @SubscribeEvent public static void entitySpecific(PlayerInteractEvent.EntityInteractSpecific e){if(e.getLevel() instanceof ServerLevel l&&!allowed(e.getEntity(),l,e.getTarget().blockPosition(),"entity.interact"))e.setCanceled(true);}
    @SubscribeEvent public static void attack(AttackEntityEvent e){if(e.getEntity().level() instanceof ServerLevel l&&!(e.getTarget() instanceof Player)&&!allowed(e.getEntity(),l,e.getTarget().blockPosition(),"entity.damage"))e.setCanceled(true);}
    @SubscribeEvent public static void tools(BlockEvent.BlockToolModificationEvent e){if(e.getLevel() instanceof ServerLevel l&&!allowed(e.getPlayer(),l,e.getPos(),"block.modify"))e.setCanceled(true);}
    @SubscribeEvent public static void mobDestroy(net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent e){
        if(e.getEntity().level() instanceof ServerLevel l&&(e.getState().is(CLAIM.get())||!universal(l,e.getPos(),"environment.mob_griefing")))e.setCanceled(true);
    }
    @SubscribeEvent public static void mobGrief(net.neoforged.neoforge.event.entity.EntityMobGriefingEvent e){
        // This event has no target position. Only vanilla mobs are gated here;
        // target-aware destruction events apply the exact chunk policy.
        if(e.getEntity() instanceof Mob mob&&BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft")&&!(mob instanceof net.minecraft.world.entity.monster.Creeper)&&mob.level() instanceof ServerLevel l&&!universal(l,mob.blockPosition(),"environment.mob_griefing"))e.setCanGrief(false);
    }
    @SubscribeEvent public static void trample(BlockEvent.FarmlandTrampleEvent e){if(e.getLevel() instanceof ServerLevel l&&!universal(l,e.getPos(),"environment.farmland"))e.setCanceled(true);}
    @SubscribeEvent public static void fluid(BlockEvent.FluidPlaceBlockEvent e){if(e.getLevel() instanceof ServerLevel l&&blockFluids(l,e.getLiquidPos(),e.getPos()))e.setCanceled(true);}
    @SubscribeEvent public static void piston(PistonEvent.Pre e){if(!(e.getLevel() instanceof ServerLevel l)||!active())return;var r=e.getStructureHelper();if(r==null||!r.resolve())return;var d=r.getPushDirection();for(BlockPos p:r.getToPush()){if(l.getBlockState(p).is(CLAIM.get())||blockPiston(l,e.getPos(),p)||blockPiston(l,p,p.relative(d))){e.setCanceled(true);return;}}for(BlockPos p:r.getToDestroy())if(l.getBlockState(p).is(CLAIM.get())||blockPiston(l,e.getPos(),p)){e.setCanceled(true);return;}}
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate e){if(!(e.getLevel() instanceof ServerLevel l)||!active())return;
        var source=e.getExplosion().getDirectSourceEntity();
        String node=source!=null&&source.getType()==EntityType.CREEPER?"environment.creeper":source!=null&&(source.getType()==EntityType.TNT||source.getType()==EntityType.TNT_MINECART)?"environment.tnt":null;
        if(node!=null)e.getAffectedBlocks().removeIf(p->!universal(l,p,node));}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(!(e.getEntity() instanceof ServerPlayer p)||!active())return;String id=p.getUUID().toString();if(!Objects.equals(state().players.put(id,p.getGameProfile().getName()),p.getGameProfile().getName()))store.dirty();var f=state().factionOf(id);if(f!=null&&!f.motd.isBlank())tell(p,f.name+": "+f.motd);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){UUID id=e.getEntity().getUUID();bypass.remove(id);chat.remove(id);debug.remove(id);lastDenial.remove(id);interactions.remove(id);menus.remove(id);FactionCommands.pending.remove(id.toString());GuiNetwork.forget(id);}
    static void message(ServerPlayer p,String text,boolean announce){var f=state().own(p.getUUID().toString());JournalChat.add(f.id,p.getGameProfile().getName(),text,announce);GuiNetwork.publishChat(p,f);var color=ChatFormatting.getByName(f.color);if(color==null)color=ChatFormatting.WHITE;
        var msg=Component.literal("["+f.name+"]").withStyle(color)
            .append(Component.literal((announce?" [ANNOUNCEMENT] ":" ")+p.getGameProfile().getName()+": "+text).withStyle(ChatFormatting.WHITE));
        for(var target:p.getServer().getPlayerList().getPlayers())if(f.members.containsKey(target.getUUID().toString()))target.sendSystemMessage(msg);}
    @SubscribeEvent public static void chat(ServerChatEvent e){if(!active()||!chat.contains(e.getPlayer().getUUID()))return;e.setCanceled(true);try{message(e.getPlayer(),e.getRawText(),false);}catch(IllegalArgumentException ex){tell(e.getPlayer(),ex.getMessage());}}
    static void tick(MinecraftServer s){if(!pending.isEmpty()){for(Pending p:pending)if(!p.level.getBlockState(p.pos).is(CLAIM.get())){var c=state().removeAnchor(dim(p.level),p.pos.getX(),p.pos.getY(),p.pos.getZ());if(c!=null)changed(c.faction,"world","claims","Anchor absent after world update: "+c.ref());}pending.clear();}}
}

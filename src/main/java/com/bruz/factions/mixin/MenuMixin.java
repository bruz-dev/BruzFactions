package com.bruz.factions.mixin;
import com.bruz.factions.BruzFactions;
import com.bruz.factions.Protection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.*;
/** Recheck block-backed menu permissions on each operation, including shift-click. */
@Mixin(AbstractContainerMenu.class)
public abstract class MenuMixin {
    @Inject(method="clicked",at=@At("HEAD"),cancellable=true)
    private void bruz$click(int index,int button,ClickType click,Player player,CallbackInfo ci){
        if(!(player instanceof ServerPlayer p)||!BruzFactions.active())return;
        AbstractContainerMenu menu=(AbstractContainerMenu)(Object)this;
        Slot slot=index>=0&&index<menu.slots.size()?menu.slots.get(index):null;
        boolean personal=slot!=null&&slot.container==p.getInventory();
        boolean all=click==ClickType.QUICK_CRAFT||click==ClickType.PICKUP_ALL||click==ClickType.QUICK_MOVE;
        if(!all&&(slot==null||personal))return;
        boolean insert=false,extract=false;
        switch(click){case QUICK_MOVE->{insert=personal;extract=!personal;}case PICKUP_ALL,THROW,CLONE->extract=true;case QUICK_CRAFT->insert=true;case SWAP->{insert=true;extract=true;}case PICKUP->{insert=!menu.getCarried().isEmpty();extract=menu.getCarried().isEmpty()||slot!=null&&slot.hasItem();}}
        Set<BlockEntity> targets=new HashSet<>();
        if(all){for(Slot s:menu.slots)if(s.container instanceof BlockEntity b)targets.add(b);}else if(slot!=null&&slot.container instanceof BlockEntity b)targets.add(b);
        for(BlockEntity b:targets){var level=b.getLevel();if(level!=null&&(!BruzFactions.allowed(p,level,b.getBlockPos(),"container.open")||insert&&!BruzFactions.allowed(p,level,b.getBlockPos(),"container.insert")||extract&&!BruzFactions.allowed(p,level,b.getBlockPos(),"container.extract"))){ci.cancel();return;}}
        if(!Protection.menuAllowed(p,menu,insert,extract))ci.cancel();
    }
}

package com.bruz.factions.client.gui;

import com.bruz.factions.BruzFactions;
import com.bruz.factions.GuiNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid=BruzFactions.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class FactionClient {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        GuiNetwork.clientView=view->{
            var mc=Minecraft.getInstance();
            if(mc.player==null)return;
            if(mc.screen instanceof FactionPanel panel)panel.update(view);
            else if(view.open())mc.setScreen(new FactionScreen(view));
        };
        NeoForge.EVENT_BUS.addListener(FactionClient::message);
    }
    private static void message(ClientChatReceivedEvent.System event){
        String text=event.getMessage().getString();
        if(text.startsWith("[Factions] ")&&Minecraft.getInstance().screen instanceof FactionPanel panel)
            panel.feedback=text.substring(11);
    }
}

package com.bruz.factions.client.gui;

import com.bruz.factions.BruzFactions;
import com.bruz.factions.GuiNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid=BruzFactions.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class FactionClient {
    private static final KeyMapping OPEN=new KeyMapping("key.bruzfactions.open",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_UNKNOWN,"key.categories.bruzfactions");
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event){event.register(OPEN);}
    private static void tick(ClientTickEvent.Post event){
        while(OPEN.consumeClick()){
            var mc=Minecraft.getInstance();
            if(mc.screen!=null||mc.player==null||mc.getConnection()==null)continue;
            var root=mc.getConnection().getCommands().getRoot().getChild("f");
            if(root!=null&&root.getChild("ui")!=null)mc.getConnection().sendCommand("f ui");
        }
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        GuiNetwork.clientView=view->{
            var mc=Minecraft.getInstance();
            if(mc.player==null)return;
            if(mc.screen instanceof FactionPanel panel)panel.update(view);
            else if(view.open())mc.setScreen(new FactionScreen(view));
        };
        GuiNetwork.clientChat=chat->{
            var mc=Minecraft.getInstance();
            if(mc.screen instanceof FactionPanel panel&&chat.faction().equals(panel.view.settings().get("factionId")))panel.view=panel.view.withChat(chat.rows());
        };
        NeoForge.EVENT_BUS.addListener(FactionClient::message);
        NeoForge.EVENT_BUS.addListener(FactionClient::tick);
    }
    private static void message(ClientChatReceivedEvent.System event){
        String text=event.getMessage().getString();
        if(text.startsWith("[Factions] ")&&Minecraft.getInstance().screen instanceof FactionPanel panel)
            panel.feedback=text.substring(11);
    }
}

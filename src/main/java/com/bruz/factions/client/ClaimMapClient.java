package com.bruz.factions.client;

import com.bruz.factions.BruzFactions;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.event.FullscreenMapEvent;
import journeymap.api.v2.client.event.MappingEvent;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client entry point, discovered by JourneyMap, not loaded on a dedicated server. */
@JourneyMapPlugin(apiVersion="2.0.0")
public final class ClaimMapClient implements IClientPlugin {
    private String lastRef;
    private long lastClick;
    @Override public String getModId(){return BruzFactions.ID;}
    @Override public void initialize(IClientAPI api){
        BruzFactions.LOGGER.info("BruzFactions JourneyMap client editor initialized");
        NeoForge.EVENT_BUS.addListener(this::feedback);
        FullscreenEventRegistry.FULLSCREEN_MAP_CLICK_EVENT.subscribe(getModId(),this::click);
        FullscreenEventRegistry.FULLSCREEN_POPUP_MENU_EVENT.subscribe(getModId(),event->{
            String ref=lastRef;
            if(ref==null||System.currentTimeMillis()-lastClick>1500||!supported())return;
            Screen parent=Minecraft.getInstance().screen;
            event.getPopupMenu().addMenuItem("BruzFactions: Manage chunk",b->open(parent,ref));
        });
        ClientEventRegistry.MAPPING_EVENT.subscribe(getModId(),e->{
            if(e.getStage()==MappingEvent.Stage.MAPPING_STARTED){
                Minecraft.getInstance().execute(()->{if(supported())send("f map refresh");});
            }else{lastRef=null;lastClick=0;}
        });
    }
    private void feedback(ClientChatReceivedEvent.System event){
        String text=event.getMessage().getString();
        if(!text.startsWith("[Factions] "))return;
        Minecraft.getInstance().execute(()->{
            var screen=Minecraft.getInstance().screen;
            if(screen instanceof ClaimEditorScreen editor)editor.result(text.substring(11));
            else if(screen instanceof ClaimRuleScreen rule)rule.result(text.substring(11));
        });
    }
    private void click(FullscreenMapEvent.ClickEvent event){
        if(event.getStage()!=FullscreenMapEvent.Stage.PRE||event.getButton()!=1||!supported())return;
        var pos=event.getLocation();
        if(pos==null||event.getLevel()==null)return;
        lastRef=event.getLevel().location()+" "+(pos.getX()>>4)+" "+(pos.getZ()>>4);
        lastClick=System.currentTimeMillis();
        if(Screen.hasShiftDown()){
            event.cancel();
            open(Minecraft.getInstance().screen,lastRef);
        }
    }
    private static void open(Screen parent,String ref){
        Minecraft.getInstance().execute(()->{Minecraft.getInstance().setScreen(new ClaimEditorScreen(parent,ref));send("f claim info \""+ref+"\"");});
    }
    static boolean supported(){
        var connection=Minecraft.getInstance().getConnection();
        if(connection==null)return false;
        var root=connection.getCommands().getRoot().getChild("f");
        var map=root==null?null:root.getChild("map");
        return map!=null&&map.getChild("status")!=null;
    }
    static boolean send(String command){
        if(!supported())return false;
        var connection=Minecraft.getInstance().getConnection();
        if(connection==null)return false;
        connection.sendCommand(command);
        return true;
    }
}

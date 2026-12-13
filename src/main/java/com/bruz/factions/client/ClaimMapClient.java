package com.bruz.factions.client;

import com.bruz.factions.BruzFactions;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.event.MappingEvent;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import net.minecraft.client.Minecraft;

/** Passive lifecycle bridge only. No screens, click handlers or popup menus. */
@JourneyMapPlugin(apiVersion="2.0.0")
public final class ClaimMapClient implements IClientPlugin {
    @Override public String getModId(){return BruzFactions.ID;}
    @Override public void initialize(IClientAPI api){
        BruzFactions.LOGGER.info("BruzFactions JourneyMap passive display initialized");
        ClientEventRegistry.MAPPING_EVENT.subscribe(getModId(),event->{
            if(event.getStage()!=MappingEvent.Stage.MAPPING_STARTED)return;
            Minecraft.getInstance().execute(()->{
                var connection=Minecraft.getInstance().getConnection();
                if(connection==null)return;
                var root=connection.getCommands().getRoot().getChild("f");
                var map=root==null?null:root.getChild("map");
                if(map!=null&&map.getChild("refresh")!=null)connection.sendCommand("f map refresh");
            });
        });
    }
}

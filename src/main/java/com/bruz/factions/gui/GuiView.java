package com.bruz.factions.gui;
import java.util.*;

/** Explicit client view, never a serialized State or foreign claim database. */
public record GuiView(boolean open,String faction,String color,String description,String owner,
                      boolean isOwner,int memberCount,int claimCount,int claimLimit,
                      Set<String> capabilities,Map<String,String> settings,
                      Map<String,List<Row>> pages,Map<String,List<Policy>> policies,
                      List<String> personalNodes,boolean truncated) {
    public record Row(String ref,String title,String subtitle,Map<String,String> data){}
    public record Policy(String node,String explicit,String effective,String source){}
    public List<Row> rows(String page){return pages.getOrDefault(page,List.of());}
    public boolean can(String capability){return capabilities.contains(capability);}
    public GuiView withChat(List<Row> chat){var updated=new LinkedHashMap<>(pages);updated.put("Chat",List.copyOf(chat));return new GuiView(open,faction,color,description,owner,isOwner,memberCount,claimCount,claimLimit,capabilities,settings,updated,policies,personalNodes,truncated);}
    public boolean member(){return !faction.isEmpty();}
}

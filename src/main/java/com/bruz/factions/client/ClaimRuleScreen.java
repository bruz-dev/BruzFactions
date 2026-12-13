package com.bruz.factions.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Scoped permission editor; no client-side authority or hidden-claim requests. */
final class ClaimRuleScreen extends Screen {
    private final Screen parent;
    private final String ref;
    private EditBox subject,node;
    private int kind;
    private static final String[] KINDS={"everyone","members","outsiders","rank","player","faction"};
    private String feedback="Choose subject and permission node.";
    ClaimRuleScreen(Screen parent,String ref){super(Component.literal("BruzFactions — Chunk permissions"));this.parent=parent;this.ref=ref;}
    @Override protected void init(){
        int x=width/2-150,y=Math.max(30,(height-176)/2);
        var cycle=Button.builder(Component.literal("Subject: "+KINDS[kind]),b->{kind=(kind+1)%KINDS.length;b.setMessage(Component.literal("Subject: "+KINDS[kind]));subject.setVisible(kind>=3);}).bounds(x,y+10,148,20).build();
        addRenderableWidget(cycle);
        subject=field(x+152,y+10,"Rank/player/faction");subject.setVisible(kind>=3);
        node=field(x,y+45,"e.g. turtle.dig");
        node.setWidth(300);
        String[] states={"allow","deny","unset"};
        for(int i=0;i<states.length;i++){String state=states[i];btn(x+i*101,y+75,98,state,()->set(state));}
        btn(x,y+103,148,"List rule",()->{String s=target();if(s!=null)send("f perm info claim "+ref+" "+s);});
        btn(x+152,y+103,148,"Back",this::onClose);
    }
    private EditBox field(int x,int y,String hint){var f=new EditBox(font,x,y,148,20,Component.literal(hint));f.setHint(Component.literal(hint));f.setMaxLength(64);addRenderableWidget(f);return f;}
    private void btn(int x,int y,int w,String label,Runnable r){addRenderableWidget(Button.builder(Component.literal(label),b->r.run()).bounds(x,y,w,20).build());}
    private String target(){if(kind<3)return KINDS[kind];String s=subject.getValue();if(!s.matches("[A-Za-z0-9_-]{1,32}")){feedback="Enter a valid subject name.";return null;}return KINDS[kind]+" "+s;}
    private void set(String state){String s=target();if(s==null)return;String n=node.getValue();if(!n.matches("[a-z]+\\.([a-z_]+|\\*)")){feedback="Enter a node such as block.break or turtle.*.";return;}send("f perm set claim "+ref+" "+s+" \""+n+"\" "+state);}
    private void send(String cmd){feedback=ClaimMapClient.send(cmd)?"Request sent. See game chat for the server result.":"BruzFactions server commands not available.";}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){renderBackground(g,mx,my,partial);int x=width/2-150,y=Math.max(30,(height-176)/2);g.drawCenteredString(font,title,width/2,y-18,0xFFFFFF);g.drawString(font,"Permission node",x,y+33,0xFFFFFF);super.render(g,mx,my,partial);g.drawCenteredString(font,font.plainSubstrByWidth(feedback,Math.max(40,width-20)),width/2,y+136,0xCCCCCC);}
    void result(String value){feedback=value;}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}

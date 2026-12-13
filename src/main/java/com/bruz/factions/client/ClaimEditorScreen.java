package com.bruz.factions.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** All mutations go through the existing authoritative Brigadier handlers. */
final class ClaimEditorScreen extends Screen {
    private final Screen parent;
    private final String ref;
    private final String quoted;
    private EditBox name,group;
    private String feedback="Select an action. Server permissions always apply.";
    ClaimEditorScreen(Screen parent,String ref){
        super(Component.literal("BruzFactions — Claim management"));
        this.parent=parent;this.ref=ref;this.quoted="\""+ref+"\"";
    }
    @Override protected void init(){
        int x=width/2-150,y=Math.max(30,(height-222)/2);
        name=field(x,y+20,148,"Claim name");
        group=field(x,y+68,148,"Group name");
        btn(x+152,y+20,72,"Rename",()->{if(valid(name))send("f claim name "+quoted+" "+name.getValue());});
        btn(x+228,y+20,72,"Clear name",()->send("f claim unname "+quoted));
        btn(x+152,y+68,72,"Assign",()->{if(valid(group))send("f group add "+group.getValue()+" "+quoted);});
        btn(x+228,y+68,72,"Remove",()->{if(valid(group))send("f group remove "+group.getValue()+" "+quoted);});
        String[] modes={"inherit","private","shared","public"};
        for(int i=0;i<modes.length;i++){
            String mode=modes[i];
            btn(x+i*76,y+112,72,mode,()->{
                if(mode.equals("public")||mode.equals("shared"))confirm("Change visibility to "+mode+"? Previously shared coordinates cannot be recalled.",()->send("f map visibility claim "+quoted+" "+mode));
                else send("f map visibility claim "+quoted+" "+mode);
            });
        }
        btn(x,y+140,98,"Inspect",()->send("f claim info "+quoted));
        btn(x+101,y+140,98,"Permissions",()->minecraft.setScreen(new ClaimRuleScreen(this,quoted)));
        btn(x+202,y+140,98,"Refresh map",()->send("f map refresh"));
        btn(x,y+166,98,"Unclaim",()->confirm("Remove the physical claim anchor and release this chunk?",()->send("f unclaim "+quoted)));
        btn(x+101,y+166,98,"Map status",()->send("f map status"));
        btn(x+202,y+166,98,"Back",this::onClose);
    }
    private EditBox field(int x,int y,int w,String hint){
        var f=new EditBox(font,x,y,w,20,Component.literal(hint));
        f.setMaxLength(32);f.setHint(Component.literal(hint));addRenderableWidget(f);return f;
    }
    private void btn(int x,int y,int w,String text,Runnable callback){
        addRenderableWidget(Button.builder(Component.literal(text),b->callback.run()).bounds(x,y,w,20).build());
    }
    private boolean valid(EditBox field){
        if(field.getValue().matches("[A-Za-z0-9_-]{1,32}"))return true;
        feedback="Enter a name using letters, digits, underscores or hyphens.";return false;
    }
    private void send(String cmd){
        feedback=ClaimMapClient.send(cmd)?"Request sent. Server result is in game chat.":"BruzFactions server commands not available.";
    }
    private void confirm(String title,Runnable action){
        minecraft.setScreen(new ConfirmScreen(ok->{minecraft.setScreen(this);if(ok)action.run();},Component.literal(title),Component.literal(ref)));
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g,mouseX,mouseY,partial);
        int x=width/2-150,y=Math.max(30,(height-222)/2);
        g.drawCenteredString(font,title,width/2,y-25,0xFFFFFF);
        g.drawCenteredString(font,ref,width/2,y-12,0xB8C8D8);
        g.drawString(font,"Claim name",x,y+8,0xFFFFFF);
        g.drawString(font,"Claim group (existing group)",x,y+56,0xFFFFFF);
        g.drawString(font,"Visibility",x,y+100,0xFFFFFF);
        super.render(g,mouseX,mouseY,partial);
        g.drawCenteredString(font,font.plainSubstrByWidth(feedback,Math.max(40,width-20)),width/2,y+194,0xD0D0D0);
        g.drawCenteredString(font,"Place a physical Claim Block to acquire new territory.",width/2,y+207,0xAAAAAA);
    }
    void result(String value){feedback=value;}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}

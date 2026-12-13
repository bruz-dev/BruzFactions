package com.bruz.factions.client.gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

final class ChoicePanel extends FactionPanel {
    private final FactionPanel parent;private final List<String> values;private final Consumer<String> choice;
    private int offset,rowCount;private String query="";
    private final List<Button> buttons=new ArrayList<>();private List<String> filtered=List.of();private Button prev,next;
    ChoicePanel(FactionPanel parent,String title,List<String> values,Consumer<String> choice){super(title,parent.view);this.parent=parent;this.values=List.copyOf(values);this.choice=choice;}
    @Override protected void init(){
        int w=Math.min(width-24,340),x=(width-w)/2;buttons.clear();
        EditBox search=new EditBox(font,x,35,w,20,Component.literal("Search options"));search.setMaxLength(64);search.setHint(Component.literal("Search options..."));search.setValue(query);addRenderableWidget(search);
        rowCount=Math.max(1,(height-110)/22);
        for(int i=0;i<rowCount;i++){int index=i;buttons.add(button(x,60+i*22,w,20,"",true,()->{if(offset+index>=filtered.size())return;String v=filtered.get(offset+index);minecraft.setScreen(parent);choice.accept(v);}));}
        int y=height-45;prev=button(x,y,60,20,"Previous",false,()->{offset=Math.max(0,offset-rowCount);updateRows();});button(x+64,y,w-128,20,"Back",true,this::onClose);next=button(x+w-60,y,60,20,"Next",false,()->{offset+=rowCount;updateRows();});
        search.setResponder(value->{query=value;offset=0;updateRows();});updateRows();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);filtered=values.stream().filter(v->v.toLowerCase(Locale.ROOT).contains(q)).toList();
        offset=Math.min(offset,Math.max(0,((filtered.size()-1)/rowCount)*rowCount));
        for(int i=0;i<buttons.size();i++){Button b=buttons.get(i);int n=offset+i;b.visible=n<filtered.size();b.active=b.visible;if(b.visible){String v=filtered.get(n);b.setMessage(Component.literal(v));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(v)));}}
        prev.active=offset>0;next.active=offset+rowCount<filtered.size();
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){offset=Math.max(0,offset+(vertical<0?rowCount:-rowCount));updateRows();return true;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){frame(g);if(filtered.isEmpty())text(g,"No matching options",12,65,width-24,MUTED);super.render(g,mx,my,partial);}
    @Override public void onClose(){minecraft.setScreen(parent);}
}

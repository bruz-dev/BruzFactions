package com.bruz.factions.client.gui;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import java.util.function.Consumer;

final class ChoicePanel extends FactionPanel {
    private final FactionPanel parent;private final List<String> values;private final Consumer<String> choice;private int page;
    ChoicePanel(FactionPanel parent,String title,List<String> values,Consumer<String> choice){super(title,parent.view);this.parent=parent;this.values=List.copyOf(values);this.choice=choice;}
    @Override protected void init(){int w=Math.min(width-24,320),x=(width-w)/2;int rows=Math.max(1,(height-85)/22),last=Math.max(0,(values.size()-1)/rows);page=Math.min(page,last);
        for(int i=0;i<rows&&page*rows+i<values.size();i++){String v=values.get(page*rows+i);button(x,35+i*22,w,20,v,true,()->{minecraft.setScreen(parent);choice.accept(v);});}
        int y=height-45;button(x,y,60,20,"Previous",page>0,()->{page--;rebuildWidgets();});button(x+64,y,w-128,20,"Back",true,this::onClose);button(x+w-60,y,60,20,"Next",page<last,()->{page++;rebuildWidgets();});
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){frame(g);if(values.isEmpty())text(g,"No available options",12,42,width-24,MUTED);super.render(g,mx,my,partial);}
    @Override public void onClose(){minecraft.setScreen(parent);}
}

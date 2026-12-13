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
    private final List<Button> buttons=new ArrayList<>();private List<String> filtered=List.of();
    private final Set<String> expanded=new HashSet<>();
    private record Entry(String value,String category,boolean header){}
    private List<Entry> entries=List.of();
    private boolean permissionChoices(){String title=getTitle().getString();return title.equals("Permission")||title.equals("Choose permission");}
    ChoicePanel(FactionPanel parent,String title,List<String> values,Consumer<String> choice){super(title,parent.view);this.parent=parent;this.values=List.copyOf(values);this.choice=choice;}
    @Override protected void init(){
        resetLayout();
        int w=Math.min(journalWidth()-40,340),x=(journalWidth()-w)/2;buttons.clear();
        EditBox search=field(x,35,w,20,Component.literal("Search options"));search.setMaxLength(64);search.setHint(Component.literal("Search options..."));search.setValue(query);addRenderableWidget(search);
        rowCount=Math.max(1,(journalHeight()-110)/ROW);
        for(int i=0;i<rowCount;i++){int index=i;buttons.add(rowButton(x,60+i*ROW,w-BAR-2,ROW_H,"",true,()->{if(offset+index>=entries.size())return;Entry e=entries.get(offset+index);if(e.header){if(!expanded.add(e.category))expanded.remove(e.category);updateRows();return;}minecraft.setScreen(parent);choice.accept(e.value);}));}
        button(x,journalHeight()-53,w,ROW_H,"Back",true,this::onClose);
        scrollList(x,60,w,rowCount*ROW,rowCount,()->entries.size(),()->offset,v->{offset=v;updateRows();});
        search.setResponder(value->{query=value;offset=0;updateRows();});updateRows();
    }
    private void updateRows(){
        String q=query.toLowerCase(Locale.ROOT);filtered=values.stream().filter(v->v.toLowerCase(Locale.ROOT).contains(q)).toList();
        var list=new ArrayList<Entry>();
        if(permissionChoices()){
            var groups=new TreeMap<String,List<String>>();for(String v:filtered){String cat=v.contains(".")?v.substring(0,v.indexOf('.')):v;groups.computeIfAbsent(cat,k->new ArrayList<>()).add(v);}
            for(var group:groups.entrySet()){String cat=group.getKey();list.add(new Entry("",cat,true));if(expanded.contains(cat)||!q.isBlank())for(String v:group.getValue())list.add(new Entry(v,cat,false));}
        }else for(String v:filtered)list.add(new Entry(v,"",false));
        entries=list;offset=clampOffset(offset,entries.size(),rowCount);
        for(int i=0;i<buttons.size();i++){Button b=buttons.get(i);int n=offset+i;b.visible=n<entries.size();b.active=b.visible;if(b.visible){Entry e=entries.get(n);categoryButton(b,e.header);String v=e.header?(expanded.contains(e.category)||!q.isBlank()?"v  ":">  ")+e.category.toUpperCase(Locale.ROOT):e.value;b.setMessage(Component.literal(v));b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(e.header?e.category:e.value)));}}
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){frame(g,mx,my);int w=Math.min(journalWidth()-40,340),x=(journalWidth()-w)/2;if(filtered.isEmpty())text(g,"No matching options",x,65,w,MUTED);endFrame(g);super.render(g,mx,my,partial);textTooltip(g,mx,my);}
    @Override public void onClose(){minecraft.setScreen(parent);}
}

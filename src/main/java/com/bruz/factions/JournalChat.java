package com.bruz.factions;
import com.bruz.factions.gui.GuiView.Row;
import java.util.*;

final class JournalChat {
    private static final Map<String,ArrayDeque<Row>> history=new HashMap<>();
    static void add(String faction,String sender,String text,boolean announce){
        if(!announce)return;
        var queue=history.computeIfAbsent(faction,k->new ArrayDeque<>());
        queue.addLast(new Row(UUID.randomUUID().toString(),sender,text,Map.of("announcement",Boolean.toString(announce))));
        while(queue.size()>32)queue.removeFirst();
    }
    static List<Row> rows(String faction){var q=history.get(faction);return q==null?List.of():List.copyOf(q);}
    static void clear(){history.clear();}
}

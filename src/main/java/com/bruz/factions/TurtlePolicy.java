package com.bruz.factions;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Thread-bound context for a CC command, never a player ownership grant. */
public final class TurtlePolicy {
    private static final ThreadLocal<String> ACTION=new ThreadLocal<>();
    private TurtlePolicy(){}
    public static String current(){return ACTION.get();}
    public static String enter(String action){String previous=ACTION.get();ACTION.set(action);return previous;}
    public static void exit(String previous){if(previous==null)ACTION.remove();else ACTION.set(previous);}
    public static boolean permits(Level level,BlockPos pos,String node){
        String action=current();
        if(action==null)return false;
        String required=switch(node){
            case "block.break"->"turtle.dig";
            case "block.place"->"turtle.place";
            case "container.insert","container.extract"->"turtle.transfer";
            default->"turtle.interact";
        };
        return BruzFactions.universal(level,pos,action)&&BruzFactions.universal(level,pos,required);
    }
}

package com.bruz.factions.mixin;

import com.bruz.factions.BruzFactions;
import com.bruz.factions.TurtlePolicy;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleCommand;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.shared.turtle.core.InteractDirection;
import dan200.computercraft.shared.turtle.core.MoveDirection;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.lang.reflect.Field;

/** CC:Tweaked 1.119.0 command dispatch. Optional when CC is absent. */
@Pseudo
@Mixin(targets="dan200.computercraft.shared.turtle.core.TurtleBrain",remap=false)
public abstract class TurtleBrainMixin {
    @Redirect(method="updateCommands",at=@At(value="INVOKE",target="Ldan200/computercraft/api/turtle/TurtleCommand;execute(Ldan200/computercraft/api/turtle/ITurtleAccess;)Ldan200/computercraft/api/turtle/TurtleCommandResult;",remap=false),remap=false)
    private TurtleCommandResult bruz$command(TurtleCommand command,ITurtleAccess turtle){
        String type=command.getClass().getSimpleName();
        String action;
        try {
            action=switch(type){
                case "TurtleMoveCommand"->"turtle.enter";
                case "TurtleToolCommand"->read(command,"verb")==TurtleVerb.DIG?"turtle.dig":"turtle.interact";
                case "TurtlePlaceCommand"->"turtle.place";
                case "TurtleDropCommand","TurtleSuckCommand"->"turtle.transfer";
                default->null;
            };
            if(action==null)return command.execute(turtle);
            Object direction=read(command,"direction");
            Direction dir=direction instanceof MoveDirection move?move.toWorldDir(turtle):((InteractDirection)direction).toWorldDir(turtle);
            var level=turtle.getLevel();BlockPos origin=turtle.getPosition(),target=origin.relative(dir);
            // Movement may leave a denied area, but may not enter another denied chunk.
            if(!BruzFactions.universal(level,target,action)||(!action.equals("turtle.enter")&&!BruzFactions.universal(level,origin,action)))
                return TurtleCommandResult.failure("Faction territory denies "+action);
            if(action.equals("turtle.dig")&&level.getBlockState(target).is(BruzFactions.CLAIM.get()))
                return TurtleCommandResult.failure("Claim anchors cannot be mined by turtles");
            String previous=TurtlePolicy.enter(action);
            try{return command.execute(turtle);}finally{TurtlePolicy.exit(previous);}
        }catch(ReflectiveOperationException e){
            BruzFactions.LOGGER.error("CC:Tweaked turtle command integration mismatch",e);
            return TurtleCommandResult.failure("Faction protection integration error");
        }
    }
    private static Object read(TurtleCommand command,String name)throws ReflectiveOperationException{
        Field field=command.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(command);
    }
}

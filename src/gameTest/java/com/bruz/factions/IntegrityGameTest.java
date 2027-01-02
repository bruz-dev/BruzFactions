package com.bruz.factions;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import static com.bruz.factions.BruzFactions.*;

@GameTestHolder(BruzFactions.ID)
@PrefixGameTestTemplate(false)
public final class IntegrityGameTest {
    @GameTest(template="si_wall")
    public static void blast(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3,3,3));
        var faction = state().create("Test"+UUID.randomUUID().toString().substring(0,8), UUID.randomUUID().toString());
        state().addClaim(faction,dim(level),pos.getX(),pos.getY(),pos.getZ(),10);
        try {
            level.setBlockAndUpdate(pos,Blocks.OBSIDIAN.defaultBlockState());
            for (int i=0;i<2;i++) {
                var tnt = new PrimedTnt(level,pos.getX()+0.5,pos.getY()+1.1,pos.getZ()+0.5,null);
                level.explode(tnt,tnt.getX(),tnt.getY(),tnt.getZ(),4,Level.ExplosionInteraction.TNT);
            }
            helper.assertTrue(level.getBlockState(pos).is(Blocks.OBSIDIAN),"Obsidian survived");
            helper.assertTrue(Integrity.describe(level,pos).contains("290 / 300"),"Resistant face receives 5 SI per blast");
            level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState());
            helper.assertTrue(Integrity.describe(level,pos).contains("10 / 20"),"Replacement carries 10 SI damage");
            var tnt = new PrimedTnt(level,0,0,0,null);
            Integrity.projectile(tnt,pos);
            Integrity.projectile(tnt,pos);
            helper.assertTrue(Integrity.describe(level,pos).contains("5 / 20"),"Duplicate impact debited once");
            Integrity.projectile(new PrimedTnt(level,0,0,0,null),pos);
            helper.assertTrue(level.getBlockState(pos).isAir(),"Breach at zero HP");
        } finally {
            state().removeAnchor(dim(level),pos.getX(),pos.getY(),pos.getZ());
        }
        helper.succeed();
    }
}

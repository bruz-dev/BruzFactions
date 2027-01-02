package com.bruz.factions;

import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import net.minecraft.core.Direction;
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
            for (var block : BuiltInRegistries.BLOCK) {
                int hp = store.integrity.health(level,pos,block.defaultBlockState());
                helper.assertTrue(hp == -1 || hp > 0,"Missing SI value for " + block);
            }
            LOGGER.info("Validated {} registered block defaults", BuiltInRegistries.BLOCK.size());
            helper.assertTrue(!Movement.assemble(level,java.util.List.of(pos),BlockPos.ZERO),"Assembly default deny");
            helper.assertTrue(!Movement.place(level,java.util.List.of(pos),v -> v),"Disassembly default deny");
            if (net.neoforged.fml.ModList.get().isLoaded("createbigcannons")) {
                var target = pos.above();
                level.setBlockAndUpdate(target,Blocks.STONE.defaultBlockState());
                com.simibubi.create.foundation.utility.BlockHelper.destroyBlock(level,target,1f);
                helper.assertTrue(level.getBlockState(target).is(Blocks.STONE),"Anonymous drill blocked");
                var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("createbigcannons:shot"));
                var shot = type.create(level);
                shot.setPos(target.getCenter().add(-2,0,0));
                shot.setDeltaMovement(20,0,0);
                shot.tick();
                helper.assertTrue(Integrity.describe(level,target).contains("30 / 60"),"CBC impact stops at wall");
                var auto = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("createbigcannons:ap_autocannon")).create(level);
                auto.setPos(target.getCenter().add(-2,0,0));
                auto.setDeltaMovement(20,0,0);
                auto.tick();
                helper.assertTrue(Integrity.describe(level,target).contains("29 / 60"),"Autocannon impact debited once");
                level.removeBlock(target,false);
                integration(helper,pos.below());
                LOGGER.info("Verified Create drill denial and CBC impact on a claimed wall");
            }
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

    private static void integration(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        try {
            for (String name : new String[]{"com.simibubi.create.content.kinetics.deployer.DeployerHandler",
                    "dev.ryanhcode.sable.api.SubLevelAssemblyHelper",
                    "dev.simulated_team.simulated.util.SimAssemblyHelper"})
                Class.forName(name);
            level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState());
            var bullet = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("tacz:bullet")).create(level);
            helper.assertTrue(bullet instanceof Integrity.Ammo, "TaCZ adapter applied");
            var hit = new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
            var method = bullet.getClass().getDeclaredMethod("onHitBlock",BlockHitResult.class,Vec3.class,Vec3.class);
            method.setAccessible(true);
            RaidWrites.tick(bullet, () -> {
                try { method.invoke(bullet,hit,pos.above().getCenter(),pos.getCenter()); }
                catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
            });
            helper.assertTrue(Integrity.describe(level,pos).contains("20 / 20"),"TaCZ small arms preserve glass");
            level.removeBlock(pos,false);
            LOGGER.info("Verified TaCZ glass protection and loaded movement adapters");
            BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(k -> k.getNamespace().equals("cbc_at"))
                .forEach(k -> LOGGER.info("CBC AT projectile candidate {}",k));
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
}

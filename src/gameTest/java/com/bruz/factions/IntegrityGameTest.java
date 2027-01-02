package com.bruz.factions;

import java.util.UUID;
import com.bruz.factions.core.State;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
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
                helper.assertTrue(level.addFreshEntity(shot),"Spawn CBC shot");
                level.tickNonPassenger(shot);
                helper.assertTrue(Integrity.describe(level,target).contains("30 / 60"),"CBC impact stops at wall");
                level.tickNonPassenger(shot);
                helper.assertTrue(!shot.isRemoved() && ((rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile)shot).isInGround(),
                    "CBC non-shattered shot lodges instead of disappearing");
                shot.discard();
                LOGGER.info("Verified spawned CBC shot survived and lodged via ServerLevel tick");
                var auto = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("createbigcannons:ap_autocannon")).create(level);
                auto.setPos(target.getCenter().add(-2,0,0));
                auto.setDeltaMovement(20,0,0);
                helper.assertTrue(level.addFreshEntity(auto),"Spawn autocannon round");
                level.tickNonPassenger(auto);
                helper.assertTrue(Integrity.describe(level,target).contains("29 / 60"),"Autocannon impact debited once");
                auto.discard();
                level.setBlockAndUpdate(target,Blocks.OBSIDIAN.defaultBlockState());
                var rocket = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("cbc_at:he_rocket")).create(level);
                rocket.setPos(target.getCenter().add(-2,0,0));
                rocket.setDeltaMovement(20,0,0);
                helper.assertTrue(level.addFreshEntity(rocket),"Spawn CBC AT rocket");
                level.tickNonPassenger(rocket);
                helper.assertTrue(Integrity.describe(level,target).contains("239 / 300"),
                    "CBC AT rocket after 31 prior damage: " + Integrity.describe(level,target));
                rocket.discard();
                level.removeBlock(target,false);
                integration(helper,pos.below());
                launcherBlasts(helper,pos);
                armedShell(helper,pos);
                LOGGER.info("Verified Create drill denial and CBC impact on a claimed wall");
            }
            level.setBlockAndUpdate(pos,Blocks.OBSIDIAN.defaultBlockState());
            State.setUniversal(faction,"environment.tnt","deny");
            var denied = new PrimedTnt(level,pos.getX()+0.5,pos.getY()+1.1,pos.getZ()+0.5,null);
            level.explode(denied,denied.getX(),denied.getY(),denied.getZ(),4,Level.ExplosionInteraction.TNT);
            helper.assertTrue(Integrity.describe(level,pos).contains("300 / 300"),"TNT opt-out");
            State.setUniversal(faction,"environment.tnt","allow");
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
            level.setBlockAndUpdate(pos,CLAIM.get().defaultBlockState());
            helper.assertTrue(Integrity.describe(level,pos).contains("80 / 100"),"Anchor inherits position damage");
            State.setUniversal(faction,"outside.assemble","allow");
            helper.assertTrue(!Movement.assemble(level,java.util.List.of(pos),BlockPos.ZERO),"Anchor immovable");
            for (int i=0;i<16;i++) Integrity.projectile(new PrimedTnt(level,0,0,0,null),pos);
            helper.assertTrue(level.getBlockState(pos).isAir(),"Anchor breached");
            Protection.tick(level.getServer());
            helper.assertTrue(claim(level,pos)==null,"Breach releases claim");
            state().addClaim(faction,dim(level),pos.getX(),pos.getY(),pos.getZ(),10);
            breachDrops(helper,pos,faction);
        } finally {
            state().removeAnchor(dim(level),pos.getX(),pos.getY(),pos.getZ());
        }
        helper.succeed();
    }

    // The anchor test leaves a 100-HP scar at this position, so all of these
    // replacements are already at zero SI. Disable TNT decay for deterministic loot.
    private static void breachDrops(GameTestHelper helper, BlockPos pos, State.Faction faction) {
        var level = helper.getLevel();
        var decay = level.getGameRules().getRule(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY);
        var blockDrops = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean oldDecay = decay.get(), oldDrops = blockDrops.get();
        decay.set(false,level.getServer());
        blockDrops.set(true,level.getServer());
        try {
            level.setBlockAndUpdate(pos,Blocks.DIRT.defaultBlockState());
            int dirt = countDrops(helper,pos,Items.DIRT);
            blastAt(helper,pos);
            helper.assertTrue(level.getBlockState(pos).isAir(),"Zero-HP dirt breached by TNT");
            helper.assertTrue(countDrops(helper,pos,Items.DIRT)==dirt+1,"TNT with decay disabled drops the dirt once");

            level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity)level.getBlockEntity(pos);
            chest.setItem(0,new ItemStack(Items.DIAMOND,17));
            State.setUniversal(faction,"environment.tnt","deny");
            blastAt(helper,pos);
            helper.assertTrue(level.getBlockState(pos).is(Blocks.CHEST) && chest.getItem(0).getCount()==17,
                "Denied TNT preserves the chest and its contents");
            helper.assertTrue(countDrops(helper,pos,Items.DIAMOND)==0,"Denied TNT does not spill contents");

            State.setUniversal(faction,"environment.tnt","allow");
            blastAt(helper,pos);
            helper.assertTrue(level.getBlockState(pos).isAir(),"Zero-HP chest breached by TNT");
            helper.assertTrue(countDrops(helper,pos,Items.DIAMOND)==17,"Explosion spills chest contents exactly once");
            helper.assertTrue(countDrops(helper,pos,Items.CHEST)==1,"Explosion drops the chest exactly once");

            level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity)level.getBlockEntity(pos)).setItem(0,new ItemStack(Items.EMERALD,11));
            var round = new PrimedTnt(level,0,0,0,null);
            RaidWrites.tick(round,() -> {
                Integrity.projectile(round,pos);
                Integrity.projectile(round,pos);
            });
            helper.assertTrue(level.getBlockState(pos).isAir(),"Direct SI breach destroys chest");
            helper.assertTrue(countDrops(helper,pos,Items.EMERALD)==11,"Direct breach spills contents exactly once");

            level.setBlockAndUpdate(pos,Blocks.DIRT.defaultBlockState());
            helper.assertTrue(!level.destroyBlock(pos,true),"SI destruction authorization cannot leak");
            blockDrops.set(false,level.getServer());
            // The old dirt drop can be destroyed by another explosion; clear it
            // to make the gamerule assertion deterministic.
            for (var item : level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(3),
                    e -> e.getItem().is(Items.DIRT))) item.discard();
            blastAt(helper,pos);
            helper.assertTrue(level.getBlockState(pos).isAir(),"Disabled block drops do not prevent breach");
            helper.assertTrue(countDrops(helper,pos,Items.DIRT)==0,"Explosion honors doTileDrops");

            blockDrops.set(true,level.getServer());
            level.setBlockAndUpdate(pos,Blocks.TNT.defaultBlockState());
            blastAt(helper,pos);
            helper.assertTrue(level.getBlockState(pos).isAir(),"TNT block breached by blast");
            var primed = level.getEntitiesOfClass(PrimedTnt.class,new AABB(pos).inflate(3));
            helper.assertTrue(primed.size()==1,"TNT breach primes exactly one charge");
            helper.assertTrue(countDrops(helper,pos,Items.TNT)==0,"Primed TNT does not drop a block item");
            primed.forEach(PrimedTnt::discard);
        } finally {
            decay.set(oldDecay,level.getServer());
            blockDrops.set(oldDrops,level.getServer());
        }
    }

    private static void blastAt(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var tnt = new PrimedTnt(level,pos.getX()+0.5,pos.getY()+1.1,pos.getZ()+0.5,null);
        level.explode(tnt,tnt.getX(),tnt.getY(),tnt.getZ(),4,Level.ExplosionInteraction.TNT);
    }

    private static int countDrops(GameTestHelper helper, BlockPos pos, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(3),
            e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    // Load actual TaCZ gun data, build the real gun and its attachment cache,
    // construct the native projectile with its normal constructor, and spawn/tick
    // it through ServerLevel. No fabricated explosion fields or BlockHitResult.
    private static void launcherBlasts(GameTestHelper helper, BlockPos pos) {
        var enabled = com.tacz.guns.config.common.AmmoConfig.EXPLOSIVE_AMMO_DESTROYS_BLOCK;
        boolean old = enabled.get();
        try {
            enabled.set(true);
            var wall = new BlockPos((pos.getX() & ~15)+8,pos.getY()+12,(pos.getZ() & ~15)+8);
            launcherBlast(helper,wall,"rpg7",1,270);
            launcherBlast(helper,wall.above(9),"m320",-1,270);
            enabled.set(false);
            launcherBlast(helper,wall.above(18),"m320",1,300);
            LOGGER.info("Verified spawned RPG-7 and M320 actual gun data and ServerLevel tick, both impact faces, terrain toggle");
        } finally {
            enabled.set(old);
        }
    }

    private static void launcherBlast(GameTestHelper helper, BlockPos target, String gun,
            int direction, int expected) {
        var level = helper.getLevel();
        for (int y=-1;y<=1;y++) for (int z=-1;z<=1;z++)
            level.setBlockAndUpdate(target.offset(0,y,z),Blocks.OBSIDIAN.defaultBlockState());
        var gunId = ResourceLocation.parse("tacz:"+gun);
        var index = com.tacz.guns.api.TimelessAPI.getCommonGunIndex(gunId).orElseThrow();
        var gunData = index.getGunData();
        var bulletData = index.getBulletData();
        var stack = com.tacz.guns.api.item.builder.GunItemBuilder.create().setId(gunId)
            .setFireMode(com.tacz.guns.api.item.gun.FireMode.SEMI).setAmmoCount(1).build();
        helper.assertTrue(!stack.isEmpty(),gun+" is a real loaded gun");
        var shooter = EntityType.ZOMBIE.create(level);
        shooter.setNoAi(true);
        shooter.setInvulnerable(true);
        shooter.setPos(target.getCenter().add(-direction*2.0,-shooter.getEyeHeight(),0));
        shooter.xOld=shooter.getX(); shooter.yOld=shooter.getY(); shooter.zOld=shooter.getZ();
        shooter.setItemSlot(EquipmentSlot.MAINHAND,stack);
        helper.assertTrue(level.addFreshEntity(shooter),"Spawn TaCZ gun operator");
        var operator = com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(shooter);
        var cache = new com.tacz.guns.resource.modifier.AttachmentCacheProperty();
        cache.eval(stack,gunData);
        operator.updateCacheProperty(cache);
        var bullet = new com.tacz.guns.entity.EntityKineticBullet(level,shooter,stack,gunData.getAmmoId(),
            gunId,false,gunData,bulletData);
        try {
            helper.assertTrue(((Integrity.Ammo)bullet).bruz$explosive(),gun+" uses the native explosive round");
            float speed = cache.getCache(com.tacz.guns.api.GunProperties.AMMO_SPEED) *
                com.tacz.guns.config.common.AmmoConfig.GLOBAL_BULLET_SPEED_MODIFIER.get().floatValue()/20f;
            // Deterministic aim without random inaccuracy, at the actual configured speed.
            bullet.shoot(0,direction==1?-90:90,speed,new org.joml.Vector2d());
            helper.assertTrue(level.addFreshEntity(bullet),"Spawn "+gun+" round");
            for (int i=0;i<5&&!bullet.isRemoved();i++) level.tickNonPassenger(bullet);
            helper.assertTrue(bullet.isRemoved(),gun+" completed its native impact");
            helper.assertTrue(Integrity.describe(level,target).contains(expected+" / 300"),
                gun+" direct contact debited exactly once: "+Integrity.describe(level,target));
            helper.assertTrue(Integrity.describe(level,target.above()).contains(expected+" / 300"),
                gun+" adjacent contact: "+Integrity.describe(level,target.above()));
            helper.assertTrue(level.getBlockState(target).is(Blocks.OBSIDIAN),"Surviving SI keeps wall intact");
        } finally {
            bullet.discard();
            shooter.discard();
            for (int y=-1;y<=1;y++) for (int z=-1;z<=1;z++) level.removeBlock(target.offset(0,y,z),false);
        }
    }

    private static void armedShell(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var target = new BlockPos((pos.getX() & ~15)+8,pos.getY()+40,(pos.getZ() & ~15)+8);
        var neighbour = target.west().above();
        var shell = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("createbigcannons:he_shell")).create(level);
        // Deterministic impact fuse, using the real CBC config and item. Reflection
        // avoids a compile dependency on Create's nested Catnip config library.
        try {
            var configs = Class.forName("rbasamoyai.createbigcannons.config.CBCConfigs");
            var server = configs.getMethod("server").invoke(null);
            var munitions = server.getClass().getField("munitions").get(server);
            var chance = munitions.getClass().getField("impactFuzeDetonationChance").get(munitions);
            var set = chance.getClass().getMethod("set",Object.class);
            Object old = chance.getClass().getMethod("get").invoke(chance);
            try {
                set.invoke(chance,1.0d);
                level.setBlockAndUpdate(target,Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(neighbour,Blocks.GLASS.defaultBlockState());
                var fuze = BuiltInRegistries.ITEM.get(ResourceLocation.parse("createbigcannons:impact_fuze"));
                shell.getClass().getMethod("setFuze",ItemStack.class).invoke(shell,new ItemStack(fuze));
                shell.setPos(target.getCenter().add(-2,0,0));
                shell.setDeltaMovement(20,0,0);
                helper.assertTrue(level.addFreshEntity(shell),"Spawn HE shell with native impact fuze");
                level.tickNonPassenger(shell);
                helper.assertTrue(Integrity.describe(level,target).contains("10 / 60"),"HE contact and blast debit once");
                helper.assertTrue(level.getBlockState(neighbour).isAir(),"Armed HE shell breaches nearby glass");
                level.tickNonPassenger(shell);
                helper.assertTrue(shell.isRemoved(),"Impact-fuzed HE shell detonated rather than lodging");
                LOGGER.info("Verified CBC impact-fuzed HE shell explosion and adjacent breach");
            } finally { set.invoke(chance,old); }
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        finally {
            shell.discard();
            level.removeBlock(target,false);
            level.removeBlock(neighbour,false);
        }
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
            level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            var transform = new dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform(
                pos,pos.above(),0,net.minecraft.world.level.block.Rotation.NONE,level);
            dev.ryanhcode.sable.api.SubLevelAssemblyHelper.moveBlocks(level,transform,java.util.List.of(pos));
            helper.assertTrue(level.getBlockState(pos).is(Blocks.STONE) && level.getBlockState(pos.above()).isAir(),
                "Sable move rejected before either write");
            level.setBlockAndUpdate(pos.above(),Blocks.STONE.defaultBlockState());
            var assembly = Class.forName("dev.simulated_team.simulated.util.SimAssemblyHelper")
                .getMethod("assembleFromSingleBlock",Level.class,BlockPos.class,BlockPos.class,boolean.class,boolean.class);
            try {
                assembly.invoke(null,level,pos,pos.above(),false,false);
                helper.fail("Simulated accepted an outside assembly");
            } catch (java.lang.reflect.InvocationTargetException ex) {
                if (!(ex.getCause() instanceof com.simibubi.create.content.contraptions.AssemblyException error)
                        || !error.component.getString().contains("Faction territory")) throw ex;
            }
            helper.assertTrue(level.getBlockState(pos).is(Blocks.STONE),"Denied assembly left cargo intact");
            level.removeBlock(pos,false);
            level.removeBlock(pos.above(),false);
            LOGGER.info("Verified Sable transfer and Simulated assembly denial");
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
}

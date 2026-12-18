package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.EntityCorePorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.LegacyRandomSource;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 엔티티 영역 2 줄(구체 엔티티): 스텁으로 부른 결과가 서버 엔티티를 직접 부른 결과와 같은가.
 * 난수를 쓰는 줄은 엔티티 난수를 같은 씨앗으로 맞춘 뒤 두 길을 견준다(난수 호출 순서까지 같아야 같은 값).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeEntityCoreTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("EntityCorePorter");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    void run(Runnable r) {
        on(() -> {
            r.run();
            return null;
        });
    }

    /** 이 시험이 만든 엔티티 — 시험이 끝나면 치운다(같은 자리에 남은 TNT 수레·몹이 다음 시험을 밀고 터뜨려 간헐 실패를 냈다). */
    private final java.util.List<Entity> spawned = new java.util.concurrent.CopyOnWriteArrayList<>();

    @AfterEach
    void clearSpawned() {
        for (Entity e : spawned) on(() -> {
            if (!e.isRemoved()) e.discard();
            return null;
        });
        spawned.clear();
    }

    Entity spawn(EntityType<?> type) {
        Entity e = type.create(level);
        e.setPos(new Vec3(at.x() + 0.5, at.y(), at.z() + 0.5));
        spawned.add(e);
        assertTrue(on(() -> level.addFreshEntity(e, SpawnReason.CUSTOM)));
        server.tick(1);
        return e;
    }

    <T extends org.domi.furnace.server.entity.Entity> T serverOf(Entity e, Class<T> c) {
        try {
            return on(() -> org.domi.furnace.api.internal.Internals.get().entityNow(((CraftEntity) e.getBukkitEntity()).furnaceHandle(), c));
        } catch (IllegalStateException ex) {
            throw new IllegalStateException(c.getSimpleName() + ": " + ex.getMessage(), ex);
        }
    }

    static void seed(org.domi.furnace.server.entity.Entity s, long seed) { ((LegacyRandomSource) s.random()).setSeed(seed); }

    /** 같은 씨앗에서 스텁과 서버 직접 호출이 같은 값을 낸다. */
    <T> void sameDraw(org.domi.furnace.server.entity.Entity s, Supplier<T> port, Supplier<T> direct) {
        for (long sd : new long[] {1L, 42L, 987654321L}) {
            T a = on(() -> {
                seed(s, sd);
                return port.get();
            });
            T b = on(() -> {
                seed(s, sd);
                return direct.get();
            });
            assertEquals(b, a, "seed " + sd);
        }
    }

    @Test
    void randomReadsMatchTheServer() {
        Entity slime = spawn(EntityType.SLIME);
        var sSlime = serverOf(slime, org.domi.furnace.server.entity.Slime.class);
        sameDraw(sSlime, () -> EntityCorePorts.Slime$getJumpDelay(slime), sSlime::getJumpDelay);
        int d = on(() -> EntityCorePorts.Slime$getJumpDelay(slime));
        assertTrue(d >= 10 && d < 30, "slime jump delay " + d);

        Entity magma = spawn(EntityType.MAGMA_CUBE);
        var sMagma = serverOf(magma, org.domi.furnace.server.entity.MagmaCube.class);
        sameDraw(sMagma, () -> EntityCorePorts.Slime$getJumpDelay(magma), sMagma::getJumpDelay);
        int m = on(() -> EntityCorePorts.Slime$getJumpDelay(magma));
        assertTrue(m >= 40 && m < 120 && m % 4 == 0, "magma cube jump delay is four times " + m);

        Entity zv = spawn(EntityType.ZOMBIE_VILLAGER);
        var sZv = serverOf(zv, org.domi.furnace.server.entity.ZombieVillager.class);
        sameDraw(sZv, () -> EntityCorePorts.ZombieVillager$getVoicePitch(zv), sZv::getVoicePitch);

        Entity enderman = spawn(EntityType.ENDERMAN);
        var sEnder = serverOf(enderman, org.domi.furnace.server.entity.Enderman.class);
        boolean moved = on(() -> {
            double x = sEnder.x(), z = sEnder.z();
            boolean ok = EntityCorePorts.EnderMan$teleport(enderman);
            return ok == (sEnder.x() != x || sEnder.z() != z);
        });
        assertTrue(moved, "teleport answers true exactly when the enderman moved");
    }

    @Test
    void writesReachTheServer() {
        Entity zombie = spawn(EntityType.ZOMBIE);
        var sZombie = serverOf(zombie, org.domi.furnace.server.entity.Zombie.class);
        var attr = org.domi.furnace.server.attribute.Attribute.SPAWN_REINFORCEMENTS;
        double viaPort = on(() -> {
            seed(sZombie, 7L);
            EntityCorePorts.Zombie$randomizeReinforcementsChance(zombie);
            return sZombie.attributes().get(attr).baseValue();
        });
        double direct = on(() -> {
            seed(sZombie, 7L);
            sZombie.randomizeReinforcementsChance();
            return sZombie.attributes().get(attr).baseValue();
        });
        assertEquals(direct, viaPort);
        assertTrue(viaPort >= 0.0 && viaPort < 0.1);

        Entity pig = spawn(EntityType.PIG);
        var sPig = serverOf(pig, org.domi.furnace.server.entity.AgeableMob.class);
        run(() -> EntityCorePorts.AgeableMob$setBaby(pig, true));
        assertEquals(-24000, (int) on(sPig::getAge));
        run(() -> EntityCorePorts.AgeableMob$ageUp(pig, 10, false));
        assertEquals(-23800, (int) on(sPig::getAge));
        run(() -> EntityCorePorts.AgeableMob$setBaby(pig, false));
        assertEquals(0, (int) on(sPig::getAge));

        Entity rabbit = spawn(EntityType.RABBIT);
        var sRabbit = serverOf(rabbit, org.domi.furnace.server.entity.Rabbit.class);
        run(() -> EntityCorePorts.Rabbit$setJumping(rabbit, true));
        assertTrue(on(sRabbit::isJumping));
        run(() -> EntityCorePorts.Rabbit$setJumping(rabbit, false));
        assertFalse(on(sRabbit::isJumping));

        // 소리 줄: 난수 두 번을 서버와 같이 쓴다(다음 값이 같다)
        for (Runnable viaPortSound : new Runnable[] {
                () -> EntityCorePorts.Entity$playSwimSound(pig, 0.5F), () -> EntityCorePorts.Entity$playEntityOnFireExtinguishedSound(pig)}) {
            float after = on(() -> {
                seed(sPig, 3L);
                viaPortSound.run();
                return sPig.random().nextFloat();
            });
            float expect = on(() -> {
                seed(sPig, 3L);
                sPig.random().nextFloat();
                sPig.random().nextFloat();
                return sPig.random().nextFloat();
            });
            assertEquals(expect, after);
        }
    }

    /** 2차: 깃발 쓰기가 서버 엔티티에 닿고 깃발 읽기가 서버 값과 같다. */
    @Test
    void flagLinesMatchTheServer() {
        Entity fox = spawn(EntityType.FOX);
        var sFox = serverOf(fox, org.domi.furnace.server.entity.Fox.class);
        for (boolean v : new boolean[] {true, false}) {
            run(() -> EntityCorePorts.Fox$setDefending(fox, v));
            assertEquals(v, (boolean) on(sFox::isDefending));
            assertEquals(v, (boolean) on(() -> EntityCorePorts.Fox$isDefending(fox)));
            run(() -> EntityCorePorts.Fox$setFaceplanted(fox, v));
            assertEquals(v, (boolean) on(sFox::isFaceplanted));
            assertEquals(v, (boolean) on(() -> EntityCorePorts.Fox$isFaceplanted(fox)));
            run(() -> EntityCorePorts.Fox$setIsInterested(fox, v));
            assertEquals(v, (boolean) on(sFox::isInterested));
            assertEquals(v, (boolean) on(() -> EntityCorePorts.Fox$isInterested(fox)));
        }
        assertEquals(on(sFox::isPouncing), on(() -> EntityCorePorts.Fox$isPouncing(fox)));
        assertEquals(on(sFox::isSleeping), on(() -> EntityCorePorts.Fox$isSleeping(fox)));

        Entity panda = spawn(EntityType.PANDA);
        var sPanda = serverOf(panda, org.domi.furnace.server.entity.Panda.class);
        run(() -> sPanda.sit(true));
        assertTrue(on(() -> EntityCorePorts.Panda$isSitting(panda)));
        assertEquals(on(sPanda::isOnBack), on(() -> EntityCorePorts.Panda$isOnBack(panda)));

        Entity bee = spawn(EntityType.BEE);
        var sBee = serverOf(bee, org.domi.furnace.server.entity.Bee.class);
        run(() -> EntityCorePorts.Bee$setHasNectar(bee, true));
        assertTrue(on(sBee::hasNectar));
        assertTrue(on(() -> EntityCorePorts.Bee$hasNectar(bee)));

        Entity horse = spawn(EntityType.HORSE);
        var sHorse = serverOf(horse, org.domi.furnace.server.entity.AbstractHorse.class);
        run(() -> EntityCorePorts.AbstractHorse$setBred(horse, true));
        assertTrue(on(sHorse::isBred));
        assertTrue(on(() -> EntityCorePorts.AbstractHorse$isBred(horse)));
        run(() -> sHorse.setEating(true));
        assertTrue(on(() -> EntityCorePorts.AbstractHorse$isEating(horse)));
        run(() -> EntityCorePorts.AbstractHorse$setStanding(horse, true));
        assertTrue(on(() -> EntityCorePorts.AbstractHorse$isStanding(horse)));
        assertFalse(on(sHorse::isEating), "standing up stops eating, like vanilla");

        Entity camel = spawn(EntityType.CAMEL);
        var sCamel = serverOf(camel, org.domi.furnace.server.entity.Camel.class);
        assertEquals(on(sCamel::isInPoseTransition), on(() -> EntityCorePorts.Camel$isInPoseTransition(camel)));

        Entity bat = spawn(EntityType.BAT);
        var sBat = serverOf(bat, org.domi.furnace.server.entity.Bat.class);
        sameDraw(sBat, () -> EntityCorePorts.Bat$getVoicePitch(bat), sBat::getVoicePitch);

        Entity villager = spawn(EntityType.VILLAGER);
        var sVillager = serverOf(villager, org.domi.furnace.server.entity.Villager.class);
        assertEquals(on(sVillager::canBreed), on(() -> EntityCorePorts.Villager$canBreed(villager)));
        assertEquals(on(sVillager::hasExcessFood), on(() -> EntityCorePorts.Villager$hasExcessFood(villager)));
        assertEquals(on(sVillager::wantsMoreFood), on(() -> EntityCorePorts.Villager$wantsMoreFood(villager)));
        assertTrue(on(() -> EntityCorePorts.Villager$wantsMoreFood(villager)), "a fresh villager has no food");

        Entity rabbit = spawn(EntityType.RABBIT);
        var sRabbit = serverOf(rabbit, org.domi.furnace.server.entity.Rabbit.class);
        run(() -> EntityCorePorts.Rabbit$startJumping(rabbit));
        assertTrue(on(sRabbit::isJumping));
    }

    /** 3차: 유전자·깃발·상태 읽기는 서버 값과 같고, 아이템·거치대 쓰기는 서버에 닿는다. */
    @Test
    void thirdBatchMatchesTheServer() {
        Entity panda = spawn(EntityType.PANDA);
        var sPanda = serverOf(panda, org.domi.furnace.server.entity.Panda.class);
        for (var g : org.domi.furnace.server.entity.Panda.Gene.values()) {
            run(() -> {
                sPanda.setMainGene(g);
                sPanda.setHiddenGene(g);
            });
            assertEquals(on(sPanda::isAggressive), on(() -> EntityCorePorts.Panda$isAggressive(panda)), g.name());
            assertEquals(on(sPanda::isBrown), on(() -> EntityCorePorts.Panda$isBrown(panda)), g.name());
            assertEquals(on(sPanda::isLazy), on(() -> EntityCorePorts.Panda$isLazy(panda)), g.name());
            assertEquals(on(sPanda::isPlayful), on(() -> EntityCorePorts.Panda$isPlayful(panda)), g.name());
            assertEquals(on(sPanda::isWeak), on(() -> EntityCorePorts.Panda$isWeak(panda)), g.name());
            assertEquals(on(sPanda::isWorried), on(() -> EntityCorePorts.Panda$isWorried(panda)), g.name());
        }
        assertEquals(on(sPanda::canPerformAction), on(() -> EntityCorePorts.Panda$canPerformAction(panda)));
        assertEquals(on(sPanda::isRolling), on(() -> EntityCorePorts.Panda$isRolling(panda)));
        assertEquals(on(sPanda::isSneezing), on(() -> EntityCorePorts.Panda$isSneezing(panda)));

        Entity fox = spawn(EntityType.FOX);
        var sFox = serverOf(fox, org.domi.furnace.server.entity.Fox.class);
        assertEquals(on(sFox::isSitting), on(() -> EntityCorePorts.Fox$isSitting(fox)));
        assertEquals(on(sFox::isFullyCrouched), on(() -> EntityCorePorts.Fox$isFullyCrouched(fox)));

        Entity bee = spawn(EntityType.BEE);
        var sBee = serverOf(bee, org.domi.furnace.server.entity.Bee.class);
        assertEquals(on(sBee::hasStung), on(() -> EntityCorePorts.Bee$hasStung(bee)));
        assertEquals(on(sBee::isFlying), on(() -> EntityCorePorts.Bee$isFlying(bee)));
        assertEquals(on(sBee::isRolling), on(() -> EntityCorePorts.Bee$isRolling(bee)));

        Entity horse = spawn(EntityType.HORSE);
        var sHorse = serverOf(horse, org.domi.furnace.server.entity.AbstractHorse.class);
        run(() -> EntityCorePorts.AbstractHorse$setTamed(horse, true));
        assertTrue(on(sHorse::isTamed));
        assertTrue(on(() -> EntityCorePorts.AbstractHorse$isTamed(horse)));
        assertEquals(on(sHorse::isSaddleable), on(() -> EntityCorePorts.AbstractHorse$isSaddleable(horse)));
        assertEquals(on(sHorse::isSaddled), on(() -> EntityCorePorts.AbstractHorse$isSaddled(horse)));

        Entity pig = spawn(EntityType.PIG);
        var sPig = serverOf(pig, org.domi.furnace.server.entity.Pig.class);
        run(() -> sPig.setSaddled(true));
        assertTrue(on(() -> EntityCorePorts.Pig$isSaddled(pig)));

        Entity wither = spawn(EntityType.WITHER);
        var sWither = serverOf(wither, org.domi.furnace.server.entity.WitherBoss.class);
        assertEquals(on(sWither::isPowered), on(() -> EntityCorePorts.WitherBoss$isPowered(wither)));
        // 위더는 소환 뒤 220틱에 폭발한다 — 같은 서버를 쓰는 다른 시험의 엔티티를 날리지 않게 바로 치운다.
        run(() -> sWither.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED));

        Entity cod = spawn(EntityType.COD);
        var sCod = serverOf(cod, org.domi.furnace.server.entity.AbstractSchoolingFish.class);
        assertEquals(on(sCod::isFollower), on(() -> EntityCorePorts.AbstractSchoolingFish$isFollower(cod)));
        assertEquals(on(sCod::canBeFollowed), on(() -> EntityCorePorts.AbstractSchoolingFish$canBeFollowed(cod)));
        assertEquals(on(sCod::getMaxSpawnClusterSize), on(() -> EntityCorePorts.AbstractSchoolingFish$getMaxSpawnClusterSize(cod)));

        Entity sniffer = spawn(EntityType.SNIFFER);
        var sSniffer = serverOf(sniffer, org.domi.furnace.server.entity.Sniffer.class);
        assertEquals(on(sSniffer::isSearching), on(() -> EntityCorePorts.Sniffer$isSearching(sniffer)));

        Entity stand = spawn(EntityType.ARMOR_STAND);
        var sStand = serverOf(stand, org.domi.furnace.server.entity.ArmorStand.class);
        run(() -> EntityCorePorts.ArmorStand$setNoBasePlate(stand, true));
        assertTrue(on(sStand::noBasePlate));

        Entity item = on(() -> ((CraftEntity) level.getWorld().dropItem(
                new org.bukkit.Location(level.getWorld(), at.x() + 0.5, at.y() + 1, at.z() + 0.5),
                new org.bukkit.inventory.ItemStack(org.bukkit.Material.STICK))).getHandle());
        server.tick(1);
        var sItem = serverOf(item, org.domi.furnace.server.entity.ItemEntity.class);
        run(() -> EntityCorePorts.ItemEntity$setNeverPickUp(item));
        assertEquals(32767, (int) on(sItem::pickupDelay));
        run(() -> EntityCorePorts.ItemEntity$setDefaultPickUpDelay(item));
        assertEquals(10, (int) on(sItem::pickupDelay));
        run(() -> EntityCorePorts.ItemEntity$setExtendedLifetime(item));
        assertEquals(-6000, (int) on(sItem::age));
        run(() -> EntityCorePorts.ItemEntity$setUnlimitedLifetime(item));
        assertEquals(-32768, (int) on(sItem::age));
    }

    /** 4차: 습격자·아기 판정·닭 기수·광차 줄 — 스텁과 서버 직접 호출이 같다. */
    @Test
    void raiderAdultChickenMinecartLines() {
        Entity pillager = spawn(EntityType.PILLAGER);
        var sP = serverOf(pillager, org.domi.furnace.server.entity.Raider.class);
        run(() -> EntityCorePorts.Raider$setWave(pillager, 3));
        assertEquals(3, (int) on(sP::getWave));
        assertEquals(3, (int) on(() -> EntityCorePorts.Raider$getWave(pillager)));
        run(() -> EntityCorePorts.Raider$setCanJoinRaid(pillager, false));
        assertFalse(on(sP::canJoinRaid));
        assertFalse(on(() -> EntityCorePorts.Raider$canJoinRaid(pillager)));
        run(() -> EntityCorePorts.Raider$setTicksOutsideRaid(pillager, 7));
        assertEquals(7, (int) on(sP::getTicksOutsideRaid));
        assertEquals(7, (int) on(() -> EntityCorePorts.Raider$getTicksOutsideRaid(pillager)));

        Entity hoglin = spawn(EntityType.HOGLIN);
        var sH = serverOf(hoglin, org.domi.furnace.server.entity.Hoglin.class);
        assertEquals(on(sH::isAdult), on(() -> EntityCorePorts.Hoglin$isAdult(hoglin)));
        Entity zoglin = spawn(EntityType.ZOGLIN);
        var sZ = serverOf(zoglin, org.domi.furnace.server.entity.Zoglin.class);
        assertEquals(on(sZ::isAdult), on(() -> EntityCorePorts.Zoglin$isAdult(zoglin)));
        Entity piglin = spawn(EntityType.PIGLIN);
        var sPi = serverOf(piglin, org.domi.furnace.server.entity.AbstractPiglin.class);
        assertEquals(on(sPi::isAdult), on(() -> EntityCorePorts.AbstractPiglin$isAdult(piglin)));

        Entity chicken = spawn(EntityType.CHICKEN);
        var sC = serverOf(chicken, org.domi.furnace.server.entity.Chicken.class);
        run(() -> EntityCorePorts.Chicken$setChickenJockey(chicken, true));
        assertTrue(on(sC::isChickenJockey));
        assertTrue(on(() -> EntityCorePorts.Chicken$isChickenJockey(chicken)));

        Entity tnt = spawn(EntityType.TNT_MINECART);
        var sT = serverOf(tnt, org.domi.furnace.server.entity.MinecartTNT.class);
        assertEquals(on(sT::getFuse), on(() -> EntityCorePorts.MinecartTNT$getFuse(tnt)));
        assertEquals(on(sT::isPrimed), on(() -> EntityCorePorts.MinecartTNT$isPrimed(tnt)));

        Entity hopper = spawn(EntityType.HOPPER_MINECART);
        var sHp = serverOf(hopper, org.domi.furnace.server.entity.MinecartHopper.class);
        run(() -> EntityCorePorts.MinecartHopper$setEnabled(hopper, false));
        assertFalse(on(sHp::isEnabled));
        assertFalse(on(() -> EntityCorePorts.MinecartHopper$isEnabled(hopper)));
    }

    /** 5차: 라바저·가스트·벡스·스트라이더·거미·좀비·라마·말·사랑·앉기·화살·줍기 줄 — 스텁과 서버 직접 호출이 같다. */
    @Test
    void batchFiveLines() {
        Entity rav = spawn(EntityType.RAVAGER);
        var sR = serverOf(rav, org.domi.furnace.server.entity.Ravager.class);
        assertEquals(on(sR::getAttackTick), on(() -> EntityCorePorts.Ravager$getAttackTick(rav)));
        assertEquals(on(sR::getStunnedTick), on(() -> EntityCorePorts.Ravager$getStunnedTick(rav)));
        assertEquals(on(sR::getRoarTick), on(() -> EntityCorePorts.Ravager$getRoarTick(rav)));

        Entity ghast = spawn(EntityType.GHAST);
        var sG = serverOf(ghast, org.domi.furnace.server.entity.Ghast.class);
        assertEquals(on(sG::getExplosionPower), on(() -> EntityCorePorts.Ghast$getExplosionPower(ghast)));
        run(() -> sG.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED));   // 플레이어에게 쏜 불덩이가 터져 곁의 시험 엔티티를 지우지 않게

        Entity vex = spawn(EntityType.VEX);
        var sV = serverOf(vex, org.domi.furnace.server.entity.Vex.class);
        assertEquals(on(sV::isCharging), on(() -> EntityCorePorts.Vex$isCharging(vex)));

        Entity strider = spawn(EntityType.STRIDER);
        var sS = serverOf(strider, org.domi.furnace.server.entity.Strider.class);
        assertEquals(on(sS::isSaddled), on(() -> EntityCorePorts.Strider$isSaddled(strider)));
        assertEquals(on(sS::isSaddleable), on(() -> EntityCorePorts.Strider$isSaddleable(strider)));

        Entity spider = spawn(EntityType.SPIDER);
        var sSp = serverOf(spider, org.domi.furnace.server.entity.Spider.class);
        run(() -> EntityCorePorts.Spider$setClimbing(spider, true));
        assertTrue(on(sSp::isClimbing));
        run(() -> EntityCorePorts.Spider$setClimbing(spider, false));
        assertFalse(on(sSp::isClimbing));

        Entity zombie = spawn(EntityType.ZOMBIE);
        var sZ = serverOf(zombie, org.domi.furnace.server.entity.Zombie.class);
        assertEquals(on(sZ::canBreakDoors), on(() -> EntityCorePorts.Zombie$canBreakDoors(zombie)));

        Entity llama = spawn(EntityType.LLAMA);
        var sL = serverOf(llama, org.domi.furnace.server.entity.Llama.class);
        assertEquals(on(sL::hasCaravanTail), on(() -> EntityCorePorts.Llama$hasCaravanTail(llama)));

        Entity sh = spawn(EntityType.SKELETON_HORSE);
        var sSh = serverOf(sh, org.domi.furnace.server.entity.SkeletonHorse.class);
        assertEquals(on(sSh::isTrap), on(() -> EntityCorePorts.SkeletonHorse$isTrap(sh)));

        Entity cow = spawn(EntityType.COW);
        var sC = serverOf(cow, org.domi.furnace.server.entity.Animal.class);
        run(() -> EntityCorePorts.Animal$setInLoveTime(cow, 600));
        assertTrue(on(sC::isInLove));
        assertTrue(on(() -> EntityCorePorts.Animal$isInLove(cow)));
        run(() -> EntityCorePorts.Animal$setInLoveTime(cow, 0));
        assertFalse(on(() -> EntityCorePorts.Animal$isInLove(cow)));

        Entity wolf = spawn(EntityType.WOLF);
        var sW = serverOf(wolf, org.domi.furnace.server.entity.TamableAnimal.class);
        run(() -> EntityCorePorts.TamableAnimal$setOrderedToSit(wolf, true));
        assertTrue(on(sW::isOrderedToSit));
        assertTrue(on(() -> EntityCorePorts.TamableAnimal$isOrderedToSit(wolf)));

        Entity horse = spawn(EntityType.HORSE);
        var sHo = serverOf(horse, org.domi.furnace.server.entity.AbstractHorse.class);
        run(() -> EntityCorePorts.AbstractHorse$setTemper(horse, 17));
        assertEquals(17, (int) on(sHo::getTemper));
        assertEquals(17, (int) on(() -> EntityCorePorts.AbstractHorse$getTemper(horse)));

        Entity stand = spawn(EntityType.ARMOR_STAND);
        var sSt = serverOf(stand, org.domi.furnace.server.entity.ArmorStand.class);
        run(() -> EntityCorePorts.ArmorStand$setSmall(stand, true));
        assertTrue(on(sSt::isSmall));

        // 화살은 한 틱 뒤 땅에 박혀 사라지므로 틱 없이 바로 쓴다
        Entity arrow = EntityType.ARROW.create(level);
        arrow.setPos(new Vec3(at.x() + 0.5, at.y() + 5, at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(arrow, SpawnReason.CUSTOM)));
        var sA = serverOf(arrow, org.domi.furnace.server.entity.AbstractArrow.class);
        run(() -> EntityCorePorts.AbstractArrow$setBaseDamage(arrow, 3.5));
        assertEquals(3.5, on(sA::getBaseDamage));
        assertEquals(3.5, on(() -> EntityCorePorts.AbstractArrow$getBaseDamage(arrow)));
        assertEquals(on(sA::isCritArrow), on(() -> EntityCorePorts.AbstractArrow$isCritArrow(arrow)));

        Entity zom = spawn(EntityType.ZOMBIE);
        var sM = serverOf(zom, org.domi.furnace.server.entity.Mob.class);
        run(() -> EntityCorePorts.Mob$setCanPickUpLoot(zom, false));
        assertFalse(on(sM::canPickUpLoot));
        assertFalse(on(() -> EntityCorePorts.Mob$canPickUpLoot(zom)));
    }

    /** 6차: 호글린·마법사 일리저·수호자·철골렘·벌·상인·벡스·드라운드·오징어·광차 줄 — 스텁과 서버 직접 호출이 같다. */
    @Test
    void batchSixLines() {
        Entity hoglin = spawn(EntityType.HOGLIN);
        var sH = serverOf(hoglin, org.domi.furnace.server.entity.Hoglin.class);
        assertEquals(on(sH::getAttackAnimationRemainingTicks), on(() -> EntityCorePorts.Hoglin$getAttackAnimationRemainingTicks(hoglin)));
        assertEquals(on(sH::canBeHunted), on(() -> EntityCorePorts.Hoglin$canBeHunted(hoglin)));
        Entity zoglin = spawn(EntityType.ZOGLIN);
        var sZ = serverOf(zoglin, org.domi.furnace.server.entity.Zoglin.class);
        assertEquals(on(sZ::getAttackAnimationRemainingTicks), on(() -> EntityCorePorts.Zoglin$getAttackAnimationRemainingTicks(zoglin)));

        Entity evoker = spawn(EntityType.EVOKER);
        var sE = serverOf(evoker, org.domi.furnace.server.entity.SpellcasterIllager.class);
        assertEquals(on(sE::isCastingSpell), on(() -> EntityCorePorts.SpellcasterIllager$isCastingSpell(evoker)));

        Entity guardian = spawn(EntityType.GUARDIAN);
        var sGu = serverOf(guardian, org.domi.furnace.server.entity.Guardian.class);
        assertEquals(on(sGu::hasActiveAttackTarget), on(() -> EntityCorePorts.Guardian$hasActiveAttackTarget(guardian)));

        Entity golem = spawn(EntityType.IRON_GOLEM);
        var sIg = serverOf(golem, org.domi.furnace.server.entity.IronGolem.class);
        run(() -> EntityCorePorts.IronGolem$setRemainingPersistentAngerTime(golem, 123));
        assertEquals(123, (int) on(sIg::getRemainingPersistentAngerTime));
        assertEquals(123, (int) on(() -> EntityCorePorts.IronGolem$getRemainingPersistentAngerTime(golem)));

        Entity bee = spawn(EntityType.BEE);
        var sB = serverOf(bee, org.domi.furnace.server.entity.Bee.class);
        assertEquals(on(sB::hasHive), on(() -> EntityCorePorts.Bee$hasHive(bee)));
        run(() -> EntityCorePorts.Bee$setStayOutOfHiveCountdown(bee, 55));

        Entity trader = spawn(EntityType.WANDERING_TRADER);
        run(() -> EntityCorePorts.WanderingTrader$setDespawnDelay(trader, 777));

        Entity vex = spawn(EntityType.VEX);
        run(() -> EntityCorePorts.Vex$setLimitedLife(vex, 300));

        Entity drowned = spawn(EntityType.DROWNED);
        run(() -> EntityCorePorts.Drowned$setSearchingForLand(drowned, true));

        Entity zv = spawn(EntityType.ZOMBIE_VILLAGER);
        run(() -> EntityCorePorts.ZombieVillager$setVillagerXp(zv, 9));

        Entity squid = spawn(EntityType.SQUID);
        var sSq = serverOf(squid, org.domi.furnace.server.entity.Squid.class);
        run(() -> EntityCorePorts.Squid$setMovementVector(squid, 0.1F, 0.0F, 0.0F));
        assertTrue(on(sSq::hasMovementVector));
        assertTrue(on(() -> EntityCorePorts.Squid$hasMovementVector(squid)));

        Entity cart = spawn(EntityType.MINECART);
        var sCa = serverOf(cart, org.domi.furnace.server.entity.AbstractMinecart.class);
        assertEquals(on(sCa::isOnRails), on(() -> EntityCorePorts.AbstractMinecart$isOnRails(cart)));
    }

    /** 7차: 엔티티 공통·아이템·위더·보트·판다·아르마딜로·크리퍼·슬라임 줄 — 스텁과 서버 직접 호출이 같다. */
    @Test
    void batchSevenLines() {
        Entity pig = spawn(EntityType.PIG);
        var sP = serverOf(pig, org.domi.furnace.server.entity.Entity.class);
        run(() -> EntityCorePorts.Entity$setInvulnerable(pig, true));
        assertTrue(on(sP::isInvulnerable));
        assertTrue(on(() -> EntityCorePorts.Entity$isInvulnerable(pig)));
        run(() -> EntityCorePorts.Entity$setRemainingFireTicks(pig, 40));
        assertEquals(on(sP::isOnPortalCooldown), on(() -> EntityCorePorts.Entity$isOnPortalCooldown(pig)));

        Entity item = on(() -> ((CraftEntity) level.getWorld().dropItem(
                new org.bukkit.Location(level.getWorld(), at.x() + 0.5, at.y() + 1, at.z() + 0.5),
                new org.bukkit.inventory.ItemStack(org.bukkit.Material.STICK))).getHandle());
        server.tick(1);
        var sI = serverOf(item, org.domi.furnace.server.entity.ItemEntity.class);
        run(() -> EntityCorePorts.ItemEntity$setPickUpDelay(item, 25));
        assertEquals(25, (int) on(sI::pickupDelay));
        run(() -> EntityCorePorts.ItemEntity$setNoPickUpDelay(item));
        assertEquals(0, (int) on(sI::pickupDelay));

        Entity wither = spawn(EntityType.WITHER);
        var sW = serverOf(wither, org.domi.furnace.server.entity.WitherBoss.class);
        run(() -> EntityCorePorts.WitherBoss$setAlternativeTarget(wither, 1, 42));
        assertEquals(42, (int) on(() -> sW.getAlternativeTarget(1)));
        assertEquals(42, (int) on(() -> EntityCorePorts.WitherBoss$getAlternativeTarget(wither, 1)));
        run(() -> sW.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED));

        Entity boat = spawn(EntityType.BOAT);
        var sB = serverOf(boat, org.domi.furnace.server.entity.Boat.class);
        run(() -> EntityCorePorts.Boat$setPaddleState(boat, true, false));
        assertEquals(on(() -> sB.getPaddleState(0)), on(() -> EntityCorePorts.Boat$getPaddleState(boat, 0)));
        assertEquals(on(() -> sB.getPaddleState(1)), on(() -> EntityCorePorts.Boat$getPaddleState(boat, 1)));

        Entity panda = spawn(EntityType.PANDA);
        var sPa = serverOf(panda, org.domi.furnace.server.entity.Panda.class);
        assertEquals(on(sPa::isScared), on(() -> EntityCorePorts.Panda$isScared(panda)));
        Entity arm = spawn(EntityType.ARMADILLO);
        var sA = serverOf(arm, org.domi.furnace.server.entity.Armadillo.class);
        assertEquals(on(sA::isScared), on(() -> EntityCorePorts.Armadillo$isScared(arm)));
        Entity creeper = spawnNoTick(EntityType.CREEPER);   // 틱 돌면 곁의 시험 플레이어 옆에서 터져 다른 시험 엔티티를 지운다 — 읽고 바로 치운다
        var sC = serverOf(creeper, org.domi.furnace.server.entity.Creeper.class);
        assertEquals(on(sC::canDropMobsSkull), on(() -> EntityCorePorts.Creeper$canDropMobsSkull(creeper)));
        run(() -> sC.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED));   // 다음 틱에 플레이어 옆에서 터지지 않게 바로 치운다
        Entity slime = spawn(EntityType.SLIME);
        var sS = serverOf(slime, org.domi.furnace.server.entity.Slime.class);
        assertEquals(on(sS::isTiny), on(() -> EntityCorePorts.Slime$isTiny(slime)));
    }

    Entity spawnNoTick(EntityType<?> type) {
        Entity e = type.create(level);
        e.setPos(new Vec3(at.x() + 0.5, at.y() + 3, at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(e, SpawnReason.CUSTOM)));
        return e;
    }

    /** 8차(카드 "바로 씀"): 구름·번개·불·플래그·사랑·습격·늑대 등 공개 한 줄짜리 — 스텁과 서버 직접 호출이 같다. */
    @Test
    void batchEightLines() {
        Entity cloud = spawnNoTick(EntityType.AREA_EFFECT_CLOUD);
        var sCl = serverOf(cloud, org.domi.furnace.server.entity.AreaEffectCloud.class);
        run(() -> {
            EntityCorePorts.AreaEffectCloud$setDuration(cloud, 321);
            EntityCorePorts.AreaEffectCloud$setDurationOnUse(cloud, -7);
            EntityCorePorts.AreaEffectCloud$setRadiusOnUse(cloud, -0.25F);
            EntityCorePorts.AreaEffectCloud$setRadiusPerTick(cloud, -0.5F);
            EntityCorePorts.AreaEffectCloud$setWaitTime(cloud, 11);
        });
        assertEquals(321, (int) on(() -> sCl.durationTicks()));

        Entity pig = spawnNoTick(EntityType.PIG);
        var sP = serverOf(pig, org.domi.furnace.server.entity.Entity.class);
        run(() -> EntityCorePorts.Entity$setRemainingFireTicks(pig, 0));
        run(() -> EntityCorePorts.Entity$igniteForTicks(pig, 40));
        assertEquals(40, (int) on(sP::remainingFireTicks));
        assertEquals(40, (int) on(() -> EntityCorePorts.Entity$getRemainingFireTicks(pig)));
        run(() -> EntityCorePorts.Entity$igniteForTicks(pig, 10));
        assertEquals(40, (int) on(sP::remainingFireTicks), "더 짧으면 바꾸지 않는다");
        run(() -> EntityCorePorts.Entity$clearFire(pig));
        assertEquals(0, (int) on(sP::remainingFireTicks));
        run(() -> EntityCorePorts.Entity$setSprinting(pig, true));
        assertTrue(on(sP::isSprinting));
        run(() -> EntityCorePorts.Entity$setShiftKeyDown(pig, true));
        assertTrue(on(sP::isShiftKeyDown));
        run(() -> EntityCorePorts.Entity$setIsInPowderSnow(pig, true));
        assertEquals(on(sP::hasGlowingTag), on(() -> EntityCorePorts.Entity$hasGlowingTag(pig)));
        assertEquals(on(sP::onGround), on(() -> EntityCorePorts.Entity$onGround(pig)));
        assertEquals(on(sP::fireImmune), on(() -> EntityCorePorts.Entity$fireImmune(pig)));
        assertEquals(on(sP::hasControllingPassenger), on(() -> EntityCorePorts.Entity$hasControllingPassenger(pig)));
        run(() -> sP.fallDistance = 9.0F);
        run(() -> EntityCorePorts.Entity$resetFallDistance(pig));
        assertEquals(0.0F, on(() -> sP.fallDistance));

        var sL = serverOf(pig, org.domi.furnace.server.entity.LivingEntity.class);
        run(() -> EntityCorePorts.LivingEntity$setNoActionTime(pig, 12));
        assertEquals(12, (int) on(sL::getNoActionTime));
        assertEquals(12, (int) on(() -> EntityCorePorts.LivingEntity$getNoActionTime(pig)));
        assertEquals(on(sL::getSpeed), on(() -> EntityCorePorts.LivingEntity$getSpeed(pig)));
        run(() -> EntityCorePorts.LivingEntity$skipDropExperience(pig));
        assertTrue(on(sL::wasExperienceConsumed));
        assertTrue(on(() -> EntityCorePorts.LivingEntity$wasExperienceConsumed(pig)));
        run(() -> EntityCorePorts.LivingEntity$setDiscardFriction(pig, true));

        var sM = serverOf(pig, org.domi.furnace.server.entity.Mob.class);
        assertEquals(on(sM::getRestrictRadius), on(() -> EntityCorePorts.Mob$getRestrictRadius(pig)));
        assertEquals(on(sM::canBeLeashed), on(() -> EntityCorePorts.Mob$canBeLeashed(pig)));

        var sA = serverOf(pig, org.domi.furnace.server.entity.Animal.class);
        run(() -> EntityCorePorts.Animal$resetLove(pig));
        assertEquals(0, (int) on(sA::inLoveTime));
        assertTrue(on(() -> EntityCorePorts.Animal$canFallInLove(pig)));
        assertEquals(on(sA::inLoveTime), on(() -> EntityCorePorts.Animal$getInLoveTime(pig)));

        Entity bee = spawnNoTick(EntityType.BEE);
        run(() -> EntityCorePorts.Bee$resetTicksWithoutNectarSinceExitingHive(bee));

        Entity camel = spawnNoTick(EntityType.CAMEL);
        var sCa = serverOf(camel, org.domi.furnace.server.entity.Camel.class);
        assertEquals(on(sCa::getJumpCooldown), on(() -> EntityCorePorts.Camel$getJumpCooldown(camel)));

        Entity creeper = spawnNoTick(EntityType.CREEPER);
        var sCr = serverOf(creeper, org.domi.furnace.server.entity.Creeper.class);
        run(() -> EntityCorePorts.Creeper$increaseDroppedSkulls(creeper));
        assertEquals(on(sCr::canDropMobsSkull), on(() -> EntityCorePorts.Creeper$canDropMobsSkull(creeper)));
        run(() -> sCr.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED));

        Entity blaze = spawnNoTick(EntityType.BLAZE);
        var sBl = serverOf(blaze, org.domi.furnace.server.entity.Blaze.class);
        assertEquals(on(sBl::isOnFire), on(() -> EntityCorePorts.Blaze$isOnFire(blaze)));
        run(() -> sBl.remove(org.domi.furnace.server.entity.Entity.RemovalReason.DISCARDED));   // 불덩이가 곁의 TNT 광차를 터뜨리지 않게

        Entity pillager = spawnNoTick(EntityType.PILLAGER);
        var sPi = serverOf(pillager, org.domi.furnace.server.entity.Raider.class);
        assertEquals(on(sPi::canJoinPatrol), on(() -> EntityCorePorts.Raider$canJoinPatrol(pillager)));
        assertEquals(on(sPi::hasActiveRaid), on(() -> EntityCorePorts.Raider$hasActiveRaid(pillager)));
        run(() -> EntityCorePorts.Pillager$onCrossbowAttackPerformed(pillager));

        Entity villager = spawnNoTick(EntityType.VILLAGER);
        var sVi = serverOf(villager, org.domi.furnace.server.entity.Villager.class);
        assertEquals(on(sVi::assignProfessionWhenSpawned), on(() -> EntityCorePorts.Villager$assignProfessionWhenSpawned(villager)));

        Entity trader = spawnNoTick(EntityType.WANDERING_TRADER);
        var sTr = serverOf(trader, org.domi.furnace.server.entity.WanderingTrader.class);
        assertEquals(on(sTr::despawnDelay), on(() -> EntityCorePorts.WanderingTrader$getDespawnDelay(trader)));

        Entity llama = spawnNoTick(EntityType.LLAMA);
        var sLl = serverOf(llama, org.domi.furnace.server.entity.Llama.class);
        assertEquals(on(sLl::inCaravan), on(() -> EntityCorePorts.Llama$inCaravan(llama)));

        Entity cod = spawnNoTick(EntityType.COD);
        var sCo = serverOf(cod, org.domi.furnace.server.entity.AbstractSchoolingFish.class);
        assertEquals(on(sCo::hasFollowers), on(() -> EntityCorePorts.AbstractSchoolingFish$hasFollowers(cod)));

        Entity turtle = spawnNoTick(EntityType.TURTLE);
        var sTu = serverOf(turtle, org.domi.furnace.server.entity.Turtle.class);
        assertEquals(on(sTu::canFallInLove), on(() -> EntityCorePorts.Turtle$canFallInLove(turtle)));

        Entity wolf = spawnNoTick(EntityType.WOLF);
        var sW = serverOf(wolf, org.domi.furnace.server.entity.Wolf.class);
        assertEquals(on(sW::canBeLeashed), on(() -> EntityCorePorts.Wolf$canBeLeashed(wolf)));

        Entity arrow = EntityType.ARROW.create(level);
        arrow.setPos(new Vec3(at.x() + 0.5, at.y() + 5, at.z() + 0.5));
        assertTrue(on(() -> level.addFreshEntity(arrow, SpawnReason.CUSTOM)));
        var sAr = serverOf(arrow, org.domi.furnace.server.entity.AbstractArrow.class);
        run(() -> EntityCorePorts.AbstractArrow$setCritArrow(arrow, true));
        assertTrue(on(sAr::isCritArrow));

        Entity xp = spawnNoTick(EntityType.EXPERIENCE_ORB);
        var sX = serverOf(xp, org.domi.furnace.server.entity.ExperienceOrb.class);
        assertEquals(on(sX::value), on(() -> EntityCorePorts.ExperienceOrb$getValue(xp)));
    }

    /** 9차(카드 "바로 씀"): 읽기 한 줄들 — 스텁과 서버 직접 호출이 같고, Ocelot 은 이름이 붙으면 먼 곳에서도 남는다. */
    @Test
    void batchNineLines() {
        Entity oc = spawnNoTick(EntityType.OCELOT);
        var sOc = serverOf(oc, org.domi.furnace.server.entity.Ocelot.class);
        run(() -> sOc.tickCount = 5000);
        assertEquals(on(() -> sOc.removeWhenFarAway(1.0e6)), on(() -> EntityCorePorts.Ocelot$removeWhenFarAway(oc, 1.0e6)));
        assertTrue(on(() -> sOc.removeWhenFarAway(1.0e6)), "이름 없고 묶이지 않은 오래된 오셀롯은 먼 곳에서 사라진다");
        run(() -> sOc.setCustomName(org.domi.furnace.api.text.Text.text("x")));
        assertFalse(on(() -> EntityCorePorts.Ocelot$removeWhenFarAway(oc, 1.0e6)), "이름이 붙으면 남는다");

        Entity cod = spawnNoTick(EntityType.COD);
        var sCod = serverOf(cod, org.domi.furnace.server.entity.AbstractFish.class);
        assertEquals(on(() -> sCod.removeWhenFarAway(4.0)), on(() -> EntityCorePorts.AbstractFish$removeWhenFarAway(cod, 4.0)));
        Entity ch = spawnNoTick(EntityType.CHICKEN);
        var sCh = serverOf(ch, org.domi.furnace.server.entity.Chicken.class);
        assertEquals(on(() -> sCh.removeWhenFarAway(4.0)), on(() -> EntityCorePorts.Chicken$removeWhenFarAway(ch, 4.0)));
        Entity mc = spawnNoTick(EntityType.MOOSHROOM);
        var sMc = serverOf(mc, org.domi.furnace.server.entity.Mooshroom.class);
        assertEquals(on(sMc::readyForShearing), on(() -> EntityCorePorts.MushroomCow$readyForShearing(mc)));
        Entity sg = spawnNoTick(EntityType.SNOW_GOLEM);
        var sSg = serverOf(sg, org.domi.furnace.server.entity.SnowGolem.class);
        assertEquals(on(sSg::readyForShearing), on(() -> EntityCorePorts.SnowGolem$readyForShearing(sg)));
        Entity ar = spawnNoTick(EntityType.ARMADILLO);
        var sAr = serverOf(ar, org.domi.furnace.server.entity.Armadillo.class);
        assertEquals(on(sAr::canStayRolledUp), on(() -> EntityCorePorts.Armadillo$canStayRolledUp(ar)));
        Entity hs = spawnNoTick(EntityType.HORSE);
        var sHs = serverOf(hs, org.domi.furnace.server.entity.AbstractHorse.class);
        assertEquals(on(sHs::canJump), on(() -> EntityCorePorts.AbstractHorse$canJump(hs)));
        assertEquals(on(sHs::isImmobile), on(() -> EntityCorePorts.AbstractHorse$isImmobile(hs)));
        Entity ax = spawnNoTick(EntityType.AXOLOTL);
        var sAx = serverOf(ax, org.domi.furnace.server.entity.Axolotl.class);
        assertEquals(on(sAx::canBeSeenAsEnemy), on(() -> EntityCorePorts.Axolotl$canBeSeenAsEnemy(ax)));
        Entity cm = spawnNoTick(EntityType.CAMEL);
        var sCm = serverOf(cm, org.domi.furnace.server.entity.Camel.class);
        assertEquals(on(sCm::refuseToMove), on(() -> EntityCorePorts.Camel$refuseToMove(cm)));
        Entity pig = spawnNoTick(EntityType.PIG);
        var sP = serverOf(pig, org.domi.furnace.server.entity.Entity.class);
        assertEquals(on(sP::isFreezing), on(() -> EntityCorePorts.Entity$isFreezing(pig)));
        assertEquals(on(sP::isInBubbleColumn), on(() -> EntityCorePorts.Entity$isInBubbleColumn(pig)));
        assertEquals(on(sP::isInWaterOrRain), on(() -> EntityCorePorts.Entity$isInWaterOrRain(pig)));
        assertEquals(on(sP::isInWaterRainOrBubble), on(() -> EntityCorePorts.Entity$isInWaterRainOrBubble(pig)));
        assertEquals(on(sP::isInWaterOrBubble), on(() -> EntityCorePorts.Entity$isInWaterOrBubble(pig)));
        run(() -> sP.setPortalCooldown());
        int viaServer = on(() -> sP.portalCooldown);
        run(() -> EntityCorePorts.Entity$setPortalCooldown(pig));
        assertEquals(viaServer, (int) on(() -> sP.portalCooldown));
    }

    /** 10차: 새로 채운 서버 메서드와 읽기 줄 — 스텁과 서버 직접 호출이 같다. */
    @Test
    void batchTenLines() {
        Entity zombie = spawnNoTick(EntityType.ZOMBIE);
        var sZ = serverOf(zombie, org.domi.furnace.server.entity.LivingEntity.class);
        assertEquals((float) on(sZ::getAbsorptionAmount), (float) on(() -> EntityCorePorts.LivingEntity$getAbsorptionAmount(zombie)));
        assertEquals((int) on(() -> (int) Math.floor(sZ.attributeValue(org.domi.furnace.server.attribute.Attribute.ARMOR))),
                (int) on(() -> EntityCorePorts.LivingEntity$getArmorValue(zombie)));
        Entity ar = spawnNoTick(EntityType.ARMADILLO);
        var sAr = serverOf(ar, org.domi.furnace.server.entity.Armadillo.class);
        assertEquals(on(sAr::shouldHideInShell), on(() -> EntityCorePorts.Armadillo$shouldHideInShell(ar)));
        assertEquals(on(sAr::shouldSwitchToScaredState), on(() -> EntityCorePorts.Armadillo$shouldSwitchToScaredState(ar)));
        Entity vi = spawnNoTick(EntityType.VILLAGER);
        var sVi = serverOf(vi, org.domi.furnace.server.entity.Villager.class);
        assertEquals(on(() -> sVi.wantsToSpawnGolem(0L)), on(() -> EntityCorePorts.Villager$wantsToSpawnGolem(vi, 0L)));
        assertEquals(on(() -> sVi.isInWater()), on(() -> EntityCorePorts.Entity$isInWater(vi)));
    }

    /** 12차: Vec3 반환 줄 — 스텁 결과의 성분이 서버 직접 호출과 같다. */
    @Test
    void batchTwelveVec3Lines() {
        Entity pig = spawnNoTick(EntityType.PIG);
        var sP = serverOf(pig, org.domi.furnace.server.entity.Entity.class);
        assertVec(on(sP::getEyePosition), on(() -> EntityCorePorts.Entity$getEyePosition(pig)));
        assertVec(on(() -> sP.getEyePosition(0.5f)), on(() -> EntityCorePorts.Entity$getEyePosition$2(pig, 0.5f)));
        assertVec(on(() -> sP.getPosition(0.25f)), on(() -> EntityCorePorts.Entity$getPosition(pig, 0.25f)));
        assertVec(on(() -> sP.getViewVector(1.0f)), on(() -> EntityCorePorts.Entity$getViewVector(pig, 1.0f)));
    }

    /** 13차: 엔티티 인자·반환 읽기 줄 — 서버 직접 호출과 같다(null 인자는 틀이 아직 거절한다 — 틀 스레드에 보고). */
    @Test
    void batchThirteenEntityArgLines() {
        Entity wolf = spawnNoTick(EntityType.WOLF);
        Entity pig = spawnNoTick(EntityType.PIG);
        var sW = serverOf(wolf, org.domi.furnace.server.entity.TamableAnimal.class);
        var sP = serverOf(pig, org.domi.furnace.server.entity.Entity.class);
        assertEquals(on(() -> sW.isOwnedBy((org.domi.furnace.server.entity.Targetable) sP)), on(() -> EntityCorePorts.TamableAnimal$isOwnedBy(wolf, pig)));
        assertTrue(on(() -> EntityCorePorts.LivingEntity$getKillCredit(wolf)) == null);
    }

    private static void assertVec(org.domi.furnace.server.entity.Vec3 want, net.minecraft.world.phys.Vec3 got) {
        assertEquals(want.x(), got.x, 0.0);
        assertEquals(want.y(), got.y, 0.0);
        assertEquals(want.z(), got.z, 0.0);
    }

    /** 11차: 새로 채운 Entity 접근자와 읽기 줄 — 스텁과 서버 직접 호출이 같다(난수를 쓰는 것은 같은 씨앗으로 맞춘다). */
    @Test
    void batchElevenLines() {
        Entity pig = spawnNoTick(EntityType.PIG);
        var sP = serverOf(pig, org.domi.furnace.server.entity.Entity.class);
        assertEquals(on(sP::canBeHitByProjectile), on(() -> EntityCorePorts.Entity$canBeHitByProjectile(pig)));
        assertEquals(on(() -> sP.distanceToSqr(1.0, 2.0, 3.0)), on(() -> EntityCorePorts.Entity$distanceToSqr(pig, 1.0, 2.0, 3.0)));
        assertEquals(on(sP::getFluidJumpThreshold), on(() -> EntityCorePorts.Entity$getFluidJumpThreshold(pig)));
        assertEquals(on(sP::getGravity), on(() -> EntityCorePorts.Entity$getGravity(pig)));
        assertEquals(on(sP::isDescending), on(() -> EntityCorePorts.Entity$isDescending(pig)));
        assertEquals(on(sP::isDiscrete), on(() -> EntityCorePorts.Entity$isDiscrete(pig)));
        assertEquals(on(sP::isInLiquid), on(() -> EntityCorePorts.Entity$isInLiquid(pig)));
        assertEquals(on(sP::isUnderWater), on(() -> EntityCorePorts.Entity$isUnderWater(pig)));
        assertTrue(on(() -> EntityCorePorts.Entity$showVehicleHealth(pig)));
        assertEquals(on(sP::shouldShowName), on(() -> EntityCorePorts.Entity$shouldShowName(pig)));
        assertEquals(on(sP::hasCustomName), on(() -> EntityCorePorts.Entity$hasCustomName(pig)));
        assertEquals(on(sP::isVehicle), on(() -> EntityCorePorts.Entity$isVehicle(pig)));
        assertEquals(on(sP::isCurrentlyGlowing), on(() -> EntityCorePorts.Entity$isCurrentlyGlowing(pig)));
        assertEquals(0.08, on(() -> EntityCorePorts.Entity$getGravity(pig)), 1e-12, "돼지는 중력 속성 0.08");
        long seed = 12345L;
        run(() -> seed(sP, seed));
        double viaStub = on(() -> EntityCorePorts.Entity$getRandomX(pig, 2.0));
        run(() -> seed(sP, seed));
        assertEquals(on(() -> sP.getRandomX(2.0)), viaStub);
        run(() -> seed(sP, seed));
        double y1 = on(() -> EntityCorePorts.Entity$getRandomY(pig));
        run(() -> seed(sP, seed));
        assertEquals(on(sP::getRandomY), y1);
        run(() -> seed(sP, seed));
        double z1 = on(() -> EntityCorePorts.Entity$getRandomZ(pig, 1.5));
        run(() -> seed(sP, seed));
        assertEquals(on(() -> sP.getRandomZ(1.5)), z1);

        var sM = serverOf(pig, org.domi.furnace.server.entity.Mob.class);
        assertEquals(on(sM::isPersistenceRequired), on(() -> EntityCorePorts.Mob$isPersistenceRequired(pig)));
        run(() -> EntityCorePorts.Mob$setPersistenceRequired(pig));
        assertTrue(on(sM::isPersistenceRequired));
        run(() -> EntityCorePorts.Mob$setXxa(pig, 0.25F));
        run(() -> EntityCorePorts.Mob$setYya(pig, 0.5F));
        run(() -> EntityCorePorts.Mob$setZza(pig, 0.75F));
        Entity bee = spawnNoTick(EntityType.BEE);
        var sB = serverOf(bee, org.domi.furnace.server.entity.Bee.class);
        assertEquals(on(sB::hasSavedFlowerPos), on(() -> EntityCorePorts.Bee$hasSavedFlowerPos(bee)));
    }
}

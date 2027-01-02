package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * Paper 1.21.1 Entity 값(바닥·물·틱·낙하·차원문·얼음·불·투명·저장·크기·방향·옛 탑승). 몸통은 Paper CraftEntity(바닐라 필드 그대로)와 같다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityValuesTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Val");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    Entity spawn(EntityType type) {
        return owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5, 90.0F, 10.0F), type));
    }

    @Test
    void mobValuesFollowVanillaFields() {
        Entity z = spawn(EntityType.SKELETON);   // 좀비는 5% 로 아기(폭 0.3)라 크기 확인이 흔들린다
        try {
            owner(() -> {
                assertEquals(origin.x() + 0.5, z.getX(), 1e-9);
                assertEquals(origin.z() + 0.5, z.getZ(), 1e-9);
                assertEquals(0.6, z.getWidth(), 1e-6);
                assertEquals(1.99, z.getHeight(), 1e-6);
                assertFalse(z.isInWater());
                assertFalse(z.isInLava());
                assertFalse(z.isInPowderedSnow());
                assertFalse(z.isInWaterOrRainOrBubbleColumn());

                z.setTicksLived(77);
                assertEquals(77, z.getTicksLived());
                assertThrows(IllegalArgumentException.class, () -> z.setTicksLived(0));
                z.setFallDistance(3.5F);
                assertEquals(3.5F, z.getFallDistance());
                z.setPortalCooldown(12);
                assertEquals(12, z.getPortalCooldown());

                assertEquals(140, z.getMaxFreezeTicks());
                z.setFreezeTicks(140);
                assertTrue(z.isFrozen());
                assertThrows(IllegalArgumentException.class, () -> z.setFreezeTicks(-1));
                z.lockFreezeTicks(true);
                assertTrue(z.isFreezeTickingLocked());
                assertEquals(0, z.getMaxFireTicks());   // 1.21.5~ Entity.getFireImmuneTicks = 0

                assertFalse(z.isVisualFire());
                z.setVisualFire(true);
                assertTrue(z.isVisualFire());

                assertFalse(z.isInvisible());
                z.setInvisible(true);
                assertTrue(z.isInvisible());

                assertTrue(z.isPersistent());
                z.setPersistent(false);
                assertFalse(z.isPersistent());

                assertFalse(z.isSneaking());
                z.setSneaking(true);
                assertTrue(z.isSneaking());

                z.setRotation(180.0F + 90.0F, 100.0F);
                assertEquals(-90.0F, z.getYaw(), 1e-4, "정규화(Location.normalizeYaw)");
                assertEquals(90.0F, z.getPitch(), 1e-4, "고개는 ±90 으로 자른다");
                assertEquals(BlockFace.EAST, z.getFacing(), "yaw -90 = 동쪽");
                assertEquals(PistonMoveReaction.MOVE, z.getPistonMoveReaction());
                return null;
            });
            server.tick(2);
            owner(() -> {
                assertEquals(140, z.getFreezeTicks(), "잠근 언 틱은 가루눈 밖에서도 줄지 않는다(Paper)");
                assertTrue(z.isInvisible(), "고정 투명은 상태 효과 갱신이 지우지 않는다");
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void ignoredByPistonsAndOldPassengerApi() {
        Entity cloud = spawn(EntityType.AREA_EFFECT_CLOUD);
        Entity pig = spawn(EntityType.PIG);
        Entity chicken = spawn(EntityType.CHICKEN);
        try {
            owner(() -> {
                assertEquals(PistonMoveReaction.IGNORE, cloud.getPistonMoveReaction());
                assertNull(pig.getPassenger());
                assertThrows(IllegalArgumentException.class, () -> pig.setPassenger(pig));
                assertTrue(pig.setPassenger(chicken));
                assertEquals(chicken, pig.getPassenger());
                return null;
            });
        } finally {
            owner(() -> { cloud.remove(); pig.remove(); chicken.remove(); return null; });
        }
    }

    @Test
    void playerValuesComeFromThePlayer() {
        Player p = Compat.player(tp.player());
        assertEquals(0.6, p.getWidth(), 1e-6);
        assertEquals(1.8, p.getHeight(), 1e-6);
        assertEquals(20, p.getMaxFireTicks(), "바닐라 Player.getFireImmuneTicks");
        for (int i = 0; i < 100 && p.getTicksLived() == 0; i++) server.tick();   // 부하 걸린 CI 에선 첫 서버 틱이 플레이어 region 에 늦게 닿는다
        assertTrue(p.getTicksLived() > 0);
        p.setFallDistance(2.0F);
        assertEquals(2.0F, p.getFallDistance());
        p.setFreezeTicks(30);
        assertEquals(30, p.getFreezeTicks());
        p.setFreezeTicks(0);
        p.setVisualFire(true);
        assertTrue(p.isVisualFire());
        p.setVisualFire(false);
        assertFalse(p.isInvisible());
        p.setInvisible(true);
        assertTrue(p.isInvisible());
        p.setInvisible(false);
        assertFalse(p.isInvisible());
        assertEquals(PistonMoveReaction.MOVE, p.getPistonMoveReaction());
    }

    @Test
    void livingValuesFollowPaperFields() {
        org.bukkit.entity.LivingEntity z = (org.bukkit.entity.LivingEntity) spawn(EntityType.ZOMBIE);
        org.bukkit.entity.LivingEntity stand = (org.bukkit.entity.LivingEntity) spawn(EntityType.ARMOR_STAND);
        org.bukkit.entity.LivingEntity axolotl = (org.bukkit.entity.LivingEntity) spawn(EntityType.AXOLOTL);
        Player killer = Compat.player(tp.player());
        try {
            owner(() -> {
                assertEquals(300, z.getMaximumAir());
                assertEquals(6000, axolotl.getMaximumAir(), "종류 기본값(아홀로틀)");
                assertTrue(axolotl.canBreatheUnderwater());
                assertTrue(z.canBreatheUnderwater(), "#can_breathe_under_water 는 언데드를 담는다");
                z.setMaximumAir(100);
                assertEquals(100, z.getMaximumAir());
                z.setRemainingAir(50);
                assertEquals(50, z.getRemainingAir());

                assertEquals(20, z.getMaximumNoDamageTicks());
                z.setMaximumNoDamageTicks(40);
                assertEquals(40, z.getMaximumNoDamageTicks());
                z.setNoDamageTicks(7);
                assertEquals(7, z.getNoDamageTicks());
                z.setLastDamage(3.0);
                assertEquals(3.0, z.getLastDamage(), 1e-6);

                assertNull(z.getKiller());
                z.setKiller(killer);
                assertEquals(killer, z.getKiller());
                z.setKiller(null);
                assertNull(z.getKiller());

                assertFalse(z.isGliding());
                z.setGliding(true);
                assertTrue(z.isGliding());
                z.setGliding(false);
                z.setSwimming(true);
                assertTrue(z.isSwimming());
                assertFalse(z.isSleeping());
                assertFalse(z.isClimbing());
                z.setJumping(true);
                assertTrue(z.isJumping());

                z.setCanPickupItems(true);
                assertTrue(z.getCanPickupItems());
                assertFalse(stand.getCanPickupItems(), "몹이 아니면 Paper bukkitPickUpLoot(기본 false)");
                stand.setCanPickupItems(true);
                assertTrue(stand.getCanPickupItems());

                assertEquals(5, z.getShieldBlockingDelay());
                z.setShieldBlockingDelay(9);
                assertEquals(9, z.getShieldBlockingDelay());
                return null;
            });
        } finally {
            owner(() -> { z.remove(); stand.remove(); axolotl.remove(); return null; });
        }
    }

    @Test
    void bodyCountsFollowPaper() {
        org.bukkit.entity.LivingEntity z = (org.bukkit.entity.LivingEntity) spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                assertEquals(0, z.getArrowsInBody());
                z.setArrowsInBody(3);
                assertEquals(3, z.getArrowsInBody());
                assertEquals(3, z.getArrowsStuck());
                z.setArrowsStuck(2);
                assertEquals(2, z.getArrowsInBody());
                z.setArrowsInBody(5, false);
                assertEquals(5, z.getArrowsInBody());
                assertThrows(IllegalArgumentException.class, () -> z.setArrowsInBody(-1));
                z.setNextArrowRemoval(40);
                assertEquals(40, z.getNextArrowRemoval());
                assertEquals(40, z.getArrowCooldown());
                z.setArrowCooldown(10);
                assertEquals(10, z.getNextArrowRemoval());
                assertThrows(IllegalArgumentException.class, () -> z.setNextArrowRemoval(-1));

                assertEquals(0, z.getBeeStingersInBody());
                z.setBeeStingersInBody(4);
                assertEquals(4, z.getBeeStingersInBody());
                assertThrows(IllegalArgumentException.class, () -> z.setBeeStingersInBody(-1));
                z.setNextBeeStingerRemoval(30);
                assertEquals(30, z.getNextBeeStingerRemoval());
                assertEquals(30, z.getBeeStingerCooldown());
                z.setBeeStingerCooldown(7);
                assertEquals(7, z.getNextBeeStingerRemoval());
                assertThrows(IllegalArgumentException.class, () -> z.setNextBeeStingerRemoval(-1));
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void activeItemAndInputsFollowPaper() {
        org.bukkit.entity.LivingEntity z = (org.bukkit.entity.LivingEntity) spawn(EntityType.SKELETON);
        try {
            owner(() -> {
                z.setAI(false);
                assertFalse(z.hasActiveItem());
                assertEquals(org.bukkit.Material.AIR, z.getActiveItem().getType());
                assertNull(z.getItemInUse());
                assertEquals(org.bukkit.inventory.EquipmentSlot.HAND, z.getActiveItemHand());
                assertEquals(0, z.getActiveItemUsedTime());

                z.getEquipment().setItemInMainHand(new org.bukkit.inventory.ItemStack(org.bukkit.Material.BOW));
                assertThrows(IllegalArgumentException.class, () -> z.startUsingItem(null));
                assertThrows(IllegalArgumentException.class, () -> z.startUsingItem(org.bukkit.inventory.EquipmentSlot.HEAD));
                z.startUsingItem(org.bukkit.inventory.EquipmentSlot.HAND);
                assertTrue(z.hasActiveItem());
                assertEquals(org.bukkit.Material.BOW, z.getActiveItem().getType());
                assertEquals(org.bukkit.Material.BOW, z.getItemInUse().getType());
                assertEquals(72000, z.getActiveItemRemainingTime());
                assertEquals(0, z.getActiveItemUsedTime());
                z.setActiveItemRemainingTime(71900);
                assertEquals(100, z.getActiveItemUsedTime());
                assertEquals(71900, z.getItemInUseTicks());
                assertThrows(IllegalArgumentException.class, () -> z.setActiveItemRemainingTime(-1));
                assertThrows(IllegalArgumentException.class, () -> z.setActiveItemRemainingTime(72001));
                z.clearActiveItem();
                assertFalse(z.hasActiveItem());

                assertThrows(IllegalArgumentException.class, () -> z.setNoActionTicks(-1));
                z.setNoActionTicks(55);
                assertEquals(55, z.getNoActionTicks());
                z.setBodyYaw(33.0F);
                assertEquals(33.0F, z.getBodyYaw(), 1e-6);
                assertEquals(0.0F, z.getForwardsMovement(), 1e-6);
                assertEquals(0.0F, z.getSidewaysMovement(), 1e-6);
                assertEquals(0.0F, z.getUpwardsMovement(), 1e-6);
                assertFalse(z.isRiptiding());
                z.setRiptiding(true);
                assertTrue(z.isRiptiding());
                z.setRiptiding(false);
                assertFalse(z.isRiptiding());
                assertFalse(z.isLeashed());
                assertFalse(z.setLeashHolder(null));
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void activeItemAndInputsOnPlayer() {
        Player p = Compat.player(tp.player());
        assertFalse(p.hasActiveItem());
        assertEquals(org.bukkit.Material.AIR, p.getActiveItem().getType());
        assertEquals(org.bukkit.inventory.EquipmentSlot.HAND, p.getActiveItemHand());
        assertEquals(0, p.getActiveItemUsedTime());
        assertEquals(0.0F, p.getForwardsMovement(), 1e-6);
        assertEquals(0.0F, p.getUpwardsMovement(), 1e-6);
        assertFalse(p.isRiptiding());
        p.setNoActionTicks(9);
        assertEquals(9, p.getNoActionTicks());
        p.setNoActionTicks(0);
    }

    @Test
    void bodyCountsOnPlayer() {
        Player p = Compat.player(tp.player());
        assertEquals(0, p.getArrowsInBody());
        p.setArrowsInBody(2, false);
        p.setBeeStingersInBody(3);
        p.setNextBeeStingerRemoval(15);
        server.tick(1);   // 플레이어 쓰기는 소유 스레드 틱에서 적용된다
        assertEquals(2, p.getArrowsInBody());
        assertEquals(3, p.getBeeStingersInBody());
        int left = p.getNextBeeStingerRemoval();
        assertTrue(left > 0 && left <= 15, "틱마다 줄어든다: " + left);
        p.setArrowsInBody(0, false);
        p.setBeeStingersInBody(0);
        server.tick(1);
        assertEquals(0, p.getArrowsInBody());
        assertEquals(0, p.getBeeStingersInBody());
    }

    @Test
    void livingValuesOnPlayer() {
        Player p = Compat.player(tp.player());
        assertEquals(300, p.getMaximumAir());
        p.setMaximumAir(200);
        assertEquals(200, p.getMaximumAir());
        p.setMaximumAir(300);
        assertEquals(20, p.getMaximumNoDamageTicks());
        assertTrue(p.getCanPickupItems(), "ServerPlayer 는 bukkitPickUpLoot = true");
        assertFalse(p.isGliding());
        assertFalse(p.isSleeping());
        assertFalse(p.canBreatheUnderwater());
        assertNull(p.getKiller());
        assertEquals(5, p.getShieldBlockingDelay());
    }

    @Test
    // 좀비는 스폰 때 5% 로 아기(눈 높이 0.93)라 1 블록 판정이 흔들린다 — 아기가 없는 스켈레톤(눈 1.74)
    void lookingDownHitsTheFloor() {
        org.bukkit.entity.LivingEntity z = (org.bukkit.entity.LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y() + 1, origin.z() + 0.5, 0.0F, 90.0F), EntityType.SKELETON));
        try {
            owner(() -> {
                for (int dy = 1; dy <= 4; dy++) world.getBlockAt(origin.x(), origin.y() + dy, origin.z()).setType(org.bukkit.Material.AIR);
                world.getBlockAt(origin.x(), origin.y(), origin.z()).setType(org.bukkit.Material.STONE);
                z.setRotation(0.0F, 90.0F);
                var b = z.getTargetBlockExact(5);
                assertNotNull(b);
                assertEquals(origin.y(), b.getY());
                assertEquals(org.bukkit.block.BlockFace.UP, z.getTargetBlockFace(5));
                var info = z.getTargetBlockInfo(5);
                assertEquals(origin.y() + 1, info.getRelativeBlock().getY());
                assertNull(z.getTargetBlockExact(1), "눈에서 바닥까지 1 블록보다 멀다");
                assertTrue(z.hasLineOfSight(new Location(world, origin.x() + 0.5, origin.y() + 1.5, origin.z() + 0.5)));
                assertFalse(z.hasLineOfSight(new Location(world, origin.x() + 0.5, origin.y() - 1.5, origin.z() + 0.5)), "돌에 막힌다");
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }
}

package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlot;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 EntityType 기본 속성·기능 플래그, LivingEntity#canUseEquipmentSlot, Player#isChunkSent(Chunk). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EntityApiGapPart2Test {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McGap2");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void entityTypeDefaultAttributesAndFeatures() {
        assertTrue(EntityType.ZOMBIE.hasDefaultAttributes());
        assertFalse(EntityType.ARROW.hasDefaultAttributes());
        assertEquals(10.0, EntityType.PIG.getDefaultAttributes().getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
        assertThrows(IllegalArgumentException.class, EntityType.ARROW::getDefaultAttributes);
        assertTrue(EntityType.PIG.isEnabledByFeature(world));
        assertThrows(IllegalArgumentException.class, () -> EntityType.UNKNOWN.isEnabledByFeature(world));
    }

    @Test
    void canUseEquipmentSlotFollowsVanillaOverrides() {
        var wolf = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.WOLF));
        var zombie = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 2.5, origin.y(), origin.z() + 0.5), EntityType.ZOMBIE));
        var stand = (LivingEntity) owner(() -> world.spawnEntity(new Location(world, origin.x() + 4.5, origin.y(), origin.z() + 0.5), EntityType.ARMOR_STAND));
        owner(() -> {
            assertTrue(wolf.canUseEquipmentSlot(EquipmentSlot.BODY));          // 늑대 갑옷
            assertTrue(zombie.canUseEquipmentSlot(EquipmentSlot.HEAD));
            assertFalse(zombie.canUseEquipmentSlot(EquipmentSlot.BODY));        // Mob: body 만 불가
            assertFalse(stand.canUseEquipmentSlot(EquipmentSlot.OFF_HAND), "팔이 없으면 손 칸을 못 쓴다");
            ((org.bukkit.entity.ArmorStand) stand).setArms(true);
            assertTrue(stand.canUseEquipmentSlot(EquipmentSlot.OFF_HAND));
            assertFalse(stand.canUseEquipmentSlot(EquipmentSlot.BODY));
            return null;
        });
    }

    @Test
    void playerCanUseEverySlotButBodyAndChunkSentOverload() throws Exception {
        var p = Compat.player(tp.player());
        assertTrue(p.canUseEquipmentSlot(EquipmentSlot.HEAD));
        assertFalse(p.canUseEquipmentSlot(EquipmentSlot.BODY));
        // 읽기 자체는 region 스레드 대기라 시험 스레드에서 못 부른다 — 겹쳐 쓴 메서드가 아니라 기본 메서드로 있는지만 본다
        var m = org.bukkit.entity.Player.class.getMethod("isChunkSent", org.bukkit.Chunk.class);
        assertTrue(m.isDefault());
    }

    @Test
    void targetEntityFollowsPaperRayRules() {
        // 청크 경계(z=0)를 가로지르는 고정 좌표: 시선 주인 z=-3.5, 가까운 것 z=0.5, 먼 것 z=4.5
        int bx = 15;
        var at = new BlockPos(bx, origin.y(), 0);
        server.loadChunk(at.chunkX(), -1);
        server.loadChunk(at.chunkX(), 0);
        // 좀비는 5% 로 새끼(키 0.975)가 나와 시선(눈높이 1.74) 아래로 빠지므로 키가 늘 같은 스켈레톤을 쓴다
        var viewer = (LivingEntity) server.onRegion(at, () -> world.spawnEntity(new Location(world, bx + 0.5, origin.y(), -3.5, 0f, 0f), EntityType.SKELETON));
        var near = (LivingEntity) server.onRegion(at, () -> world.spawnEntity(new Location(world, bx + 0.5, origin.y(), 0.5), EntityType.SKELETON));
        var far = (LivingEntity) server.onRegion(at, () -> world.spawnEntity(new Location(world, bx + 0.5, origin.y(), 4.5), EntityType.SKELETON));
        server.onRegion(at, () -> {
            viewer.setAI(false);
            near.setAI(false);
            far.setAI(false);
            var got = viewer.getTargetEntity(20, true);
            assertEquals(near, got, "viewer=" + viewer.getLocation() + " near=" + near.getLocation() + " far=" + far.getLocation() + " got=" + (got == null ? null : got.getLocation())
                   );   // 가장 가까운 것
            assertNull(viewer.getTargetEntity(2, true));               // 사거리 밖
            var ray = viewer.rayTraceEntities(20, true);
            assertEquals(near, ray.getHitEntity());
            assertTrue(ray.getHitPosition().getZ() > -0.5 && ray.getHitPosition().getZ() < 0.5, "맞은 지점 " + ray.getHitPosition());
            assertEquals(near, viewer.getTargetEntityInfo(20, true).getEntity());
            assertThrows(IllegalArgumentException.class, () -> viewer.getTargetEntity(0, true));
            assertThrows(IllegalArgumentException.class, () -> viewer.getTargetEntity(121, true));
            return null;
        });
    }
}

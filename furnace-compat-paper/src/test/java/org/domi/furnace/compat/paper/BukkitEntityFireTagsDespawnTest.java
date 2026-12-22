package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * Paper 1.21.1 Entity 불 틱·명령 태그, LivingEntity 멀어지면 사라지기, Adventure 제목 createInventory.
 * 몸통은 Paper CraftEntity·CraftLivingEntity(바닐라 remainingFireTicks·tags·Mob.persistenceRequired 그대로)와 같다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityFireTagsDespawnTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Ash");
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
        return owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void fireTicksAndTagsOnEntity() {
        Entity z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                z.setFireTicks(80);
                assertEquals(80, z.getFireTicks());
                assertTrue(z.addScoreboardTag("a"));
                assertFalse(z.addScoreboardTag("a"), "이미 있다");
                Set<String> view = z.getScoreboardTags();
                assertEquals(Set.of("a"), Set.copyOf(view));
                assertTrue(view.add("b"), "보기에 더하면 엔티티 태그가 바뀐다(Paper 는 바닐라 집합 그대로)");
                assertTrue(z.getScoreboardTags().contains("b"));
                assertTrue(view.remove("a"));
                assertFalse(z.removeScoreboardTag("a"));
                assertEquals(Set.of("b"), Set.copyOf(z.getScoreboardTags()));
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
    }

    @Test
    void invulnerableAndGlowingOnPlayer() {
        Player p = Compat.player(tp.player());
        p.setInvulnerable(true);
        p.setGlowing(true);
        assertTrue(p.isInvulnerable());
        assertTrue(p.isGlowing());
        double before = p.getHealth();
        server.tick(80);   // 접속 직후의 스폰 무적(60틱)을 넘긴다
        owner(() -> { p.damage(4.0); return null; });
        assertEquals(before, p.getHealth(), "Invulnerable 플레이어는 피해를 받지 않는다");
        p.setInvulnerable(false);
        p.setGlowing(false);
        assertFalse(p.isInvulnerable());
        assertFalse(p.isGlowing());
    }

    @Test
    void fireTicksAndTagsOnPlayer() {
        Player p = Compat.player(tp.player());
        p.setFireTicks(40);
        assertEquals(40, p.getFireTicks());
        assertTrue(p.addScoreboardTag("vip"));
        assertTrue(p.getScoreboardTags().contains("vip"));
        assertTrue(p.removeScoreboardTag("vip"));
        assertFalse(p.getScoreboardTags().contains("vip"));
        p.setFireTicks(0);
        assertFalse(p.getRemoveWhenFarAway(), "플레이어는 몹이 아니다");
    }

    @Test
    void removeWhenFarAwayFollowsPersistence() {
        LivingEntity z = (LivingEntity) spawn(EntityType.ZOMBIE);
        LivingEntity stand = (LivingEntity) spawn(EntityType.ARMOR_STAND);
        try {
            owner(() -> {
                assertTrue(z.getRemoveWhenFarAway(), "새로 소환한 좀비는 사라질 수 있다");
                z.setRemoveWhenFarAway(false);
                assertFalse(z.getRemoveWhenFarAway());
                z.setRemoveWhenFarAway(true);
                assertTrue(z.getRemoveWhenFarAway());
                assertFalse(stand.getRemoveWhenFarAway(), "몹이 아니면 false");
                stand.setRemoveWhenFarAway(true);
                assertFalse(stand.getRemoveWhenFarAway());
                return null;
            });
        } finally {
            owner(() -> { z.remove(); stand.remove(); return null; });
        }
    }

    @Test
    void adventureTitledInventories() {
        Inventory inv = Bukkit.createInventory(null, 27, net.kyori.adventure.text.Component.text("Shop", net.kyori.adventure.text.format.NamedTextColor.GOLD));
        assertEquals(27, inv.getSize());
        assertEquals(InventoryType.CHEST, inv.getType());
        assertEquals("§6Shop", ((org.bukkit.craftbukkit.inventory.CraftInventoryCustom) inv).titleText());
        assertThrows(IllegalArgumentException.class, () -> Bukkit.createInventory(null, 10, net.kyori.adventure.text.Component.text("x")));
        Inventory hopper = Bukkit.createInventory(null, InventoryType.HOPPER, net.kyori.adventure.text.Component.text("H"));
        assertEquals(5, hopper.getSize());
        Inventory untitled = Bukkit.createInventory(null, InventoryType.HOPPER, (net.kyori.adventure.text.Component) null);
        assertEquals(InventoryType.HOPPER.getDefaultTitle(), ((org.bukkit.craftbukkit.inventory.CraftInventoryCustom) untitled).titleText());
    }
}

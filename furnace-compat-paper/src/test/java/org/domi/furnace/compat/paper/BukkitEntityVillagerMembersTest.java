package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 주민 거래·평판·잠·좀비 변환과 좀비 직업 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityVillagerMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("VillMem");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void villager() {
        Villager v = spawn(EntityType.VILLAGER);
        try {
            owner(() -> {
                v.setProfession(Villager.Profession.LIBRARIAN);
                v.setVillagerLevel(1);
                assertEquals(0, v.getRestocksToday());
                v.setRestocksToday(2);
                assertEquals(2, v.getRestocksToday());
                int before = v.getRecipeCount();
                assertTrue(v.addTrades(2));
                assertEquals(before + 2, v.getRecipeCount());
                assertThrows(IllegalArgumentException.class, () -> v.addTrades(0));
                assertThrows(IllegalArgumentException.class, () -> v.increaseLevel(0));
                assertThrows(IllegalArgumentException.class, () -> v.increaseLevel(5));
                assertTrue(v.increaseLevel(2));
                assertEquals(3, v.getVillagerLevel());
                // 무직은 거래표가 없다
                v.setProfession(Villager.Profession.NONE);
                assertFalse(v.addTrades(1));
                assertFalse(v.increaseLevel(1));
                assertEquals(4, v.getVillagerLevel());
                // 평판
                java.util.UUID u = java.util.UUID.randomUUID();
                assertEquals(0, v.getReputation(u).getReputation(com.destroystokyo.paper.entity.villager.ReputationType.TRADING));
                var rep = new com.destroystokyo.paper.entity.villager.Reputation();
                rep.setReputation(com.destroystokyo.paper.entity.villager.ReputationType.TRADING, 7);
                rep.setReputation(com.destroystokyo.paper.entity.villager.ReputationType.MAJOR_NEGATIVE, 40);
                v.setReputation(u, rep);
                var got = v.getReputation(u);
                assertEquals(7, got.getReputation(com.destroystokyo.paper.entity.villager.ReputationType.TRADING));
                assertEquals(40, got.getReputation(com.destroystokyo.paper.entity.villager.ReputationType.MAJOR_NEGATIVE));
                assertTrue(got.hasReputationSet(com.destroystokyo.paper.entity.villager.ReputationType.TRADING));
                assertFalse(got.hasReputationSet(com.destroystokyo.paper.entity.villager.ReputationType.MINOR_POSITIVE));
                assertTrue(v.getReputations().containsKey(u));
                var zero = new com.destroystokyo.paper.entity.villager.Reputation();
                zero.setReputation(com.destroystokyo.paper.entity.villager.ReputationType.TRADING, 0);
                v.setReputations(java.util.Map.of(u, zero));
                assertFalse(v.getReputation(u).hasReputationSet(com.destroystokyo.paper.entity.villager.ReputationType.TRADING));
                assertEquals(40, v.getReputation(u).getReputation(com.destroystokyo.paper.entity.villager.ReputationType.MAJOR_NEGATIVE));
                v.clearReputations();
                assertTrue(v.getReputations().isEmpty());
                v.shakeHead();
                assertThrows(IllegalStateException.class, v::wakeup);
                assertFalse(v.sleep(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5)));   // 침대가 아니다
                assertThrows(IllegalArgumentException.class, () -> v.sleep(null));
                var bed = world.getBlockAt(origin.x() + 2, origin.y(), origin.z());
                bed.setType(org.bukkit.Material.RED_BED);
                assertTrue(v.sleep(bed.getLocation()));
                assertTrue(v.isSleeping());
                v.wakeup();
                assertFalse(v.isSleeping());
                return null;
            });
        } finally {
            owner(() -> { v.remove(); return null; });
        }
    }

    @Test
    void zombify() {
        Villager v = spawn(EntityType.VILLAGER);
        ZombieVillager z = owner(() -> {
            v.setProfession(Villager.Profession.FARMER);
            return v.zombify();
        });
        try {
            assertNotNull(z);
            owner(() -> {
                assertEquals(Villager.Profession.FARMER, z.getVillagerProfession());
                assertFalse(v.isValid());
                return null;
            });
        } finally {
            owner(() -> { z.remove(); return null; });
        }
        Zombie plain = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                assertNull(plain.getVillagerProfession());
                assertThrows(UnsupportedOperationException.class, () -> plain.setVillagerProfession(Villager.Profession.FARMER));
                return null;
            });
        } finally {
            owner(() -> { plain.remove(); return null; });
        }
    }
}

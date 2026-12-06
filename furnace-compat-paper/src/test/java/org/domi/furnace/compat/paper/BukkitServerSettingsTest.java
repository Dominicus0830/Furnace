package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/**
 * Paper CraftServer 의 설정 조회(server.properties·실행 값)·이름 키 월드·지역 소유(Folia API)와 NamespacedKey(Adventure Key) 규칙.
 */
class BukkitServerSettingsTest {

    @Test
    void settingsMatchServerProperties() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            assertEquals(server.internals().settings().get().serverPort, Bukkit.getPort());
            assertEquals("", Bukkit.getIp());
            assertEquals("minecraft:normal", Bukkit.getWorldType());
            assertEquals(29999984, Bukkit.getMaxWorldSize());
            assertTrue(Bukkit.getAllowEnd());
            assertTrue(Bukkit.getAllowNether());
            assertFalse(Bukkit.getAllowFlight());
            assertFalse(Bukkit.isHardcore());
            assertEquals(16, Bukkit.getSpawnRadius());
            Bukkit.setSpawnRadius(3);
            assertEquals(16, Bukkit.getSpawnRadius(), "Paper 도 bukkit.yml 에만 쓴다");
            assertTrue(Bukkit.getGenerateStructures());
            assertEquals(List.of("vanilla"), Bukkit.getInitialEnabledPacks());
            assertEquals(List.of(""), Bukkit.getInitialDisabledPacks(), "바닐라 쉼표 나누기 — 빈 값도 한 칸");
            assertEquals("", Bukkit.getResourcePack());
            assertEquals("", Bukkit.getResourcePackPrompt());
            assertFalse(Bukkit.isResourcePackRequired());
            assertFalse(Bukkit.isStopping());
            assertEquals(3, Bukkit.getTPS().length);
            assertTrue(Bukkit.getPermissionMessage().startsWith("&cI'm sorry, but you do not have permission"), Bukkit.getPermissionMessage());
            assertEquals(70, Bukkit.getMonsterSpawnLimit());
            assertEquals(400, Bukkit.getTicksPerAnimalSpawns());
            assertEquals(server.internals().world().worldDir().toAbsolutePath().getParent().toFile(), Bukkit.getWorldContainer());
            assertNotNull(Bukkit.getPluginsFolder());

            assertEquals(0, Bukkit.getIdleTimeout());
            Bukkit.setIdleTimeout(7);
            assertEquals(7, Bukkit.getIdleTimeout());
            assertEquals(7, server.internals().settings().get().playerIdleTimeout.get());

            assertEquals(GameMode.SURVIVAL, Bukkit.getDefaultGameMode());
            Bukkit.setDefaultGameMode(GameMode.CREATIVE);
            assertEquals(GameMode.CREATIVE, Bukkit.getDefaultGameMode());
            assertEquals(org.domi.furnace.server.world.GameMode.CREATIVE, server.internals().defaultGameMode());
            assertThrows(IllegalArgumentException.class, () -> Bukkit.setDefaultGameMode(null));

            assertFalse(Bukkit.hasWhitelist());
            Bukkit.setWhitelist(true);
            assertTrue(Bukkit.hasWhitelist());
            Bukkit.setWhitelist(false);
        }
    }

    @Test
    void worldByKeyAndRegionOwnership() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var overworld = Bukkit.getWorlds().get(0);
            assertSame(overworld, Bukkit.getWorld(NamespacedKey.minecraft("overworld")));
            assertSame(overworld, Bukkit.getWorld(net.kyori.adventure.key.Key.key("minecraft:overworld")));
            assertNull(Bukkit.getWorld(NamespacedKey.minecraft("nowhere")));

            Location here = new Location(overworld, 0, 64, 0);
            assertFalse(Bukkit.isOwnedByCurrentRegion(here), "시험 스레드는 region 스레드가 아니다");
            boolean[] inside = server.await(server.internals().world().submitAtChunk(new org.domi.furnace.server.world.ChunkPos(0, 0), r -> new boolean[] {
                    Bukkit.isOwnedByCurrentRegion(here), Bukkit.isOwnedByCurrentRegion(overworld, 0, 0),
                    Bukkit.isOwnedByCurrentRegion(overworld, io.papermc.paper.math.Position.block(1, 2, 3)),
                    Bukkit.isOwnedByCurrentRegion(overworld, 100_000, 100_000)}));
            assertTrue(inside[0]);
            assertTrue(inside[1]);
            assertTrue(inside[2]);
            assertFalse(inside[3], "먼 청크는 이 region 이 아니다");
        }
    }

    @Test
    void namespacedKeyIsAnAdventureKeyWithPaperRules() {
        NamespacedKey k = NamespacedKey.minecraft("stone");
        assertEquals("minecraft:stone", k.asString());
        assertEquals("minecraft", k.namespace());
        assertEquals("stone", k.value());
        assertEquals(k, net.kyori.adventure.key.Key.key("minecraft:stone"));
        assertEquals(net.kyori.adventure.key.Key.key("minecraft:stone").hashCode(), k.hashCode());
        assertNull(NamespacedKey.fromString("Minecraft:Stone"), "Paper 는 대문자를 바꾸지 않고 거른다");
        assertEquals(k, NamespacedKey.fromString(":stone"));
        assertNull(NamespacedKey.fromString("a:b:c"));
        var e = assertThrows(IllegalArgumentException.class, () -> new NamespacedKey("Bad", "x"));
        assertEquals("Invalid namespace. Must be [a-z0-9._-]: Bad", e.getMessage());
        assertEquals("bukkit", NamespacedKey.randomKey().getNamespace());
    }
}

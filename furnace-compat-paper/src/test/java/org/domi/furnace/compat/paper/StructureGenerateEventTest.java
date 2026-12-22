package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Chest;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.AsyncStructureGenerateEvent;
import org.bukkit.event.world.AsyncStructureSpawnEvent;
import org.bukkit.generator.structure.Structure;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** AsyncStructureGenerateEvent 에 단 블록·엔티티 변형기가 월드 생성 중에 돈다(Paper CraftStructureTransformer). 취소한 AsyncStructureSpawnEvent 의 구조물은 없다. */
class StructureGenerateEventTest {

    @TempDir
    Path tmp;

    public static final class Changer implements Listener {
        final Set<String> asked = ConcurrentHashMap.newKeySet();
        final Set<Throwable> errors = ConcurrentHashMap.newKeySet();
        volatile String refuse = "";
        private final NamespacedKey key = new NamespacedKey("furn", "change"), late = new NamespacedKey("furn", "late");

        @EventHandler
        public void on(AsyncStructureGenerateEvent e) {
            asked.add(e.getStructure().getKey().getKey() + "@" + e.getChunkX() + "," + e.getChunkZ() + " " + e.getCause() + " " + e.isAsynchronous());
            if (e.getStructure() != Structure.BURIED_TREASURE) {
                e.setBlockTransformer(key, (region, x, y, z, current, state) -> current);
                e.setEntityTransformer(key, this::entity);
                return;
            }
            e.setBlockTransformer(late, (region, x, y, z, current, state) -> { throw new AssertionError("뒤 처리기가 뺀 변형기"); });
            e.setBlockTransformer(key, (region, x, y, z, current, state) -> {
                try {
                    if (!(current instanceof Chest chest)) return current;
                    assertEquals(Material.CHEST, state.getOriginal().getType());
                    assertNotEquals(0L, chest.getSeed());
                    assertTrue(region.isInRegion(x, y, z));
                    region.setType(x, y + 20, z, Material.GOLD_BLOCK);
                    chest.setLootTable(null);
                    chest.getSnapshotInventory().setItem(3, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 5));
                    chest.customName(net.kyori.adventure.text.Component.text("바꾼 상자"));
                    return chest;
                } catch (Throwable t) {
                    errors.add(t);
                    throw t;
                }
            });
        }

        private boolean entity(org.bukkit.generator.LimitedRegion region, int x, int y, int z, org.bukkit.entity.Entity entity, boolean allowed) {
            try {
                if (entity.getType() == EntityType.WITCH) return false;
                entity.customName(net.kyori.adventure.text.Component.text("바꾼 " + entity.getType()));
                return allowed;
            } catch (Throwable t) {
                errors.add(t);
                throw t;
            }
        }

        @EventHandler(priority = EventPriority.HIGH)
        public void later(AsyncStructureGenerateEvent e) { e.removeBlockTransformer(late); }

        @EventHandler
        public void on(AsyncStructureSpawnEvent e) {
            if ((e.getStructure().getKey().getKey() + "@" + e.getChunkX() + "," + e.getChunkZ()).equals(refuse)) e.setCancelled(true);
        }
    }

    @Test
    void transformersRunWhileTheChunkIsGenerated() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start()) {
            Changer changer = new Changer();
            Bukkit.getPluginManager().registerEvents(changer, Bukkit.getPluginManager().getPlugin("Recorder"));
            World w = Bukkit.createWorld(new WorldCreator("changed").seed(0L));

            Location chest = w.locateNearestStructure(new Location(w, 0, 64, 0), Structure.BURIED_TREASURE, 100, false).getLocation();
            int cx = chest.getBlockX() >> 4, cz = chest.getBlockZ() >> 4;
            w.getChunkAt(cx, cz).load();
            assertTrue(changer.asked.contains("buried_treasure@" + cx + "," + cz + " WORLD_GENERATION true"), changer.asked.toString());
            server.onRegion(new BlockPos(cx << 4, 64, cz << 4), () -> {
                Chest found = null;
                for (var s : w.getChunkAt(cx, cz).getTileEntities()) if (s instanceof Chest c) found = c;
                assertNotNull(found, "상자가 있다");
                assertNull(found.getLootTable());
                assertEquals(net.kyori.adventure.text.Component.text("바꾼 상자"), found.customName());
                assertEquals(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 5), found.getInventory().getItem(3), "생성 중에 넣은 아이템이 있다");
                assertEquals(Material.GOLD_BLOCK, w.getBlockAt(found.getX(), found.getY() + 20, found.getZ()).getType());
                return null;
            });

            var hut = w.locateNearestStructure(new Location(w, 0, 64, 0), Structure.SWAMP_HUT, 100, false).getLocation();
            int hx = hut.getBlockX() >> 4, hz = hut.getBlockZ() >> 4;
            Set<EntityType> types = new java.util.HashSet<>();
            for (int x = hx; x <= hx + 1; x++) for (int z = hz; z <= hz + 1; z++) {
                int fx = x, fz = z;
                w.getChunkAt(x, z).load();
                server.onRegion(new BlockPos(x << 4, 64, z << 4), () -> {
                    for (var e : w.getChunkAt(fx, fz).getEntities()) {
                        types.add(e.getType());
                        if (e.getType() == EntityType.CAT) assertEquals(net.kyori.adventure.text.Component.text("바꾼 CAT"), e.customName());
                    }
                    return null;
                });
            }
            assertTrue(types.contains(EntityType.CAT), "고양이는 이름만 바뀌어 있다: " + types);
            assertFalse(types.contains(EntityType.WITCH), "거절한 마녀는 없다: " + types);
            assertTrue(changer.errors.isEmpty(), changer.errors.toString());

            // 시작점을 막으면 그 구조물은 없다
            World other = Bukkit.createWorld(new WorldCreator("refused").seed(0L));
            changer.refuse = "buried_treasure@" + cx + "," + cz;
            assertTrue(other.getStructures(cx, cz, Structure.BURIED_TREASURE).isEmpty());
        }
    }
}

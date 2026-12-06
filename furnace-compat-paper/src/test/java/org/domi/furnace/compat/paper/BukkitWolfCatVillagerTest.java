package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.event.entity.EntityToggleSitEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Camel;
import org.bukkit.entity.Cat;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Panda;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper Wolf·Cat·Villager·ZombieVillager 멤버, 레지스트리 값 형(Cat.Type·Wolf.Variant·Villager.Profession/Type), Sittable(여우·판다·낙타). */
class BukkitWolfCatVillagerTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    @Test
    void registryValues() throws Exception {
        try (FurnaceTestServer server = start()) {
            assertEquals(15, Villager.Profession.values().length);
            assertSame(Villager.Profession.NONE, Villager.Profession.values()[0]);
            assertEquals("LIBRARIAN", Villager.Profession.LIBRARIAN.name());
            assertEquals(9, Villager.Profession.LIBRARIAN.ordinal());
            assertEquals("entity.minecraft.villager.librarian", Villager.Profession.LIBRARIAN.translationKey());
            assertSame(Villager.Profession.FARMER, Villager.Profession.valueOf("FARMER"));
            assertThrows(IllegalArgumentException.class, () -> Villager.Profession.valueOf("NOPE"));
            assertEquals(7, Villager.Type.values().length);
            assertSame(Villager.Type.TAIGA, Registry.VILLAGER_TYPE.get(NamespacedKey.minecraft("taiga")));
            assertEquals(11, Cat.Type.values().length);
            assertSame(Cat.Type.ALL_BLACK, Cat.Type.valueOf("all_black"));
            assertEquals("minecraft:striped", Wolf.Variant.STRIPED.toString());
            assertSame(Wolf.Variant.PALE, Registry.WOLF_VARIANT.get(NamespacedKey.minecraft("pale")));
            assertEquals(9, Registry.WOLF_VARIANT.stream().count());
            assertSame(Registry.WOLF_VARIANT, Bukkit.getRegistry(Wolf.Variant.class));
            assertSame(Registry.VILLAGER_PROFESSION, Bukkit.getRegistry(Villager.Profession.class));
        }
    }

    @Test
    void mobMembers() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Pet");
            server.tick(3);
            List<String> log = new CopyOnWriteArrayList<>();
            boolean[] cancel = {false};
            Bukkit.getPluginManager().registerEvents(new Listener() {
                @EventHandler
                public void on(EntityToggleSitEvent e) {
                    log.add(e.getEntityType() + ":" + e.getSittingState());
                    e.setCancelled(cancel[0]);
                }
            }, Bukkit.getPluginManager().getPlugin("Recorder"));
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(pos, () -> {
                Location at = new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5);
                Wolf w = (Wolf) world.spawnEntity(at, EntityType.WOLF);
                w.setAware(false);
                assertFalse(w.isAngry());
                w.setAngry(true);
                assertTrue(w.isAngry());
                w.setAngry(false);
                assertFalse(w.isAngry());
                assertEquals(DyeColor.RED, w.getCollarColor());
                w.setCollarColor(DyeColor.BLUE);
                assertEquals(DyeColor.BLUE, w.getCollarColor());
                assertFalse(w.isWet());
                assertEquals((float) Math.PI / 5F, w.getTailAngle());
                w.setInterested(true);
                assertTrue(w.isInterested());
                w.setVariant(Wolf.Variant.SNOWY);
                assertSame(Wolf.Variant.SNOWY, w.getVariant());
                assertThrows(IllegalArgumentException.class, () -> w.setVariant(null));
                w.setSitting(true);
                assertTrue(w.isSitting());
                w.setSitting(false);
                assertFalse(w.isSitting());

                Cat c = (Cat) world.spawnEntity(at, EntityType.CAT);
                c.setAware(false);
                c.setCatType(Cat.Type.CALICO);
                assertSame(Cat.Type.CALICO, c.getCatType());
                assertThrows(IllegalArgumentException.class, () -> c.setCatType(null));
                c.setCollarColor(DyeColor.LIME);
                assertEquals(DyeColor.LIME, c.getCollarColor());
                c.setLyingDown(true);
                assertTrue(c.isLyingDown());
                c.setHeadUp(true);
                assertTrue(c.isHeadUp());

                Villager v = (Villager) world.spawnEntity(at, EntityType.VILLAGER);
                v.setAware(false);
                v.setProfession(Villager.Profession.CLERIC);
                assertSame(Villager.Profession.CLERIC, v.getProfession());
                v.setVillagerType(Villager.Type.SNOW);
                assertSame(Villager.Type.SNOW, v.getVillagerType());
                v.setVillagerLevel(3);
                assertEquals(3, v.getVillagerLevel());
                assertThrows(IllegalArgumentException.class, () -> v.setVillagerLevel(6));
                v.setVillagerExperience(40);
                assertEquals(40, v.getVillagerExperience());
                assertThrows(IllegalArgumentException.class, () -> v.setVillagerExperience(-1));
                assertThrows(IllegalArgumentException.class, () -> v.setProfession(null));

                ZombieVillager z = (ZombieVillager) world.spawnEntity(at, EntityType.ZOMBIE_VILLAGER);
                z.setAware(false);
                z.setVillagerProfession(Villager.Profession.MASON);
                assertSame(Villager.Profession.MASON, z.getVillagerProfession());
                z.setVillagerType(Villager.Type.DESERT);
                assertSame(Villager.Type.DESERT, z.getVillagerType());
                assertThrows(IllegalArgumentException.class, () -> z.setVillagerType(null));

                Fox f = (Fox) world.spawnEntity(at, EntityType.FOX);
                f.setAware(false);
                f.setSitting(true);
                assertTrue(f.isSitting());
                Panda p = (Panda) world.spawnEntity(at, EntityType.PANDA);
                p.setAware(false);
                p.setSitting(true);
                assertTrue(p.isSitting());
                cancel[0] = true;
                p.setSitting(false);
                assertTrue(p.isSitting(), "취소한 EntityToggleSitEvent");
                cancel[0] = false;
                Camel cm = (Camel) world.spawnEntity(at, EntityType.CAMEL);
                cm.setAware(false);
                cm.setSitting(true);
                assertTrue(cm.isSitting());
                cm.setSitting(true);   // 이미 앉음: 이벤트 없음
                return null;
            });
            assertEquals(List.of("WOLF:true", "WOLF:false", "FOX:true", "PANDA:true", "PANDA:false", "CAMEL:true"), log);
        }
    }
}

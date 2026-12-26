package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.ZombieVillager;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper Zombie·ZombieVillager·PigZombie 멤버: 문 부수기, 물속 변환, 낮에 타기, 치료, 화남. */
class BukkitZombieTest {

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

    private static <T extends Mob> T spawn(World world, BlockPos pos, int dx, EntityType type) {
        @SuppressWarnings("unchecked")
        T m = (T) world.spawnEntity(new Location(world, pos.x() + dx + 0.5, pos.y(), pos.z() + 0.5), type);
        m.setAware(false);
        return m;
    }

    @Test
    void zombieFamilyMembers() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Zed");
            server.tick(3);
            Player player = Compat.player(tp.player());
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(pos, () -> {
                Zombie z = spawn(world, pos, 0, EntityType.ZOMBIE);
                assertFalse(z.isVillager());
                assertThrows(UnsupportedOperationException.class, () -> z.setVillager(true));
                assertTrue(z.supportsBreakingDoors());
                z.setCanBreakDoors(true);
                assertTrue(z.canBreakDoors());
                z.setCanBreakDoors(false);
                assertFalse(z.canBreakDoors());
                // 물속 변환
                assertFalse(z.isConverting());
                assertThrows(IllegalStateException.class, z::getConversionTime);
                z.setConversionTime(100);
                assertTrue(z.isConverting());
                assertTrue(z.isDrowning());
                assertEquals(100, z.getConversionTime());
                z.setConversionTime(-1);
                assertFalse(z.isDrowning());
                z.startDrowning(50);
                assertEquals(50, z.getConversionTime());
                z.stopDrowning();
                assertFalse(z.isConverting());
                // 낮에 타기·팔 들기·아기
                assertTrue(z.shouldBurnInDay());
                z.setShouldBurnInDay(false);
                assertFalse(z.shouldBurnInDay());
                z.setArmsRaised(true);
                assertTrue(z.isArmsRaised());
                z.setBaby(true);
                assertTrue(z.isBaby());
                z.setBaby(false);
                assertFalse(z.isBaby());

                Zombie husk = spawn(world, pos, 2, EntityType.HUSK);
                assertFalse(husk.shouldBurnInDay(), "허스크는 타지 않는다");
                Zombie drowned = spawn(world, pos, 4, EntityType.DROWNED);
                assertTrue(drowned.shouldBurnInDay(), "드라운드는 바닐라도 낮에 탄다");
                assertFalse(drowned.supportsBreakingDoors());
                drowned.setCanBreakDoors(true);
                assertFalse(drowned.canBreakDoors(), "문 부수기를 지원하지 않는 종류");

                ZombieVillager zv = spawn(world, pos, 6, EntityType.ZOMBIE_VILLAGER);
                assertTrue(zv.isVillager());
                assertFalse(zv.isConverting());
                assertThrows(IllegalStateException.class, zv::getConversionTime);
                zv.setConversionPlayer(player);
                assertNull(zv.getConversionPlayer(), "치료 중이 아니면 바꾸지 않는다");
                zv.setConversionTime(200, false);
                assertTrue(zv.isConverting());
                assertEquals(200, zv.getConversionTime());
                assertTrue(zv.hasPotionEffect(org.bukkit.potion.PotionEffectType.INCREASE_DAMAGE), "치료는 힘 효과를 준다");
                zv.setConversionPlayer(player);
                assertEquals(player.getUniqueId(), zv.getConversionPlayer().getUniqueId());
                zv.setConversionTime(-1);
                assertFalse(zv.isConverting());
                assertNull(zv.getConversionPlayer());
                assertFalse(zv.hasPotionEffect(org.bukkit.potion.PotionEffectType.INCREASE_DAMAGE), "멈추면 힘 효과를 지운다");

                PigZombie pz = spawn(world, pos, 8, EntityType.ZOMBIFIED_PIGLIN);
                assertFalse(pz.isAngry());
                pz.setAngry(true);
                assertEquals(400, pz.getAnger());
                assertTrue(pz.isAngry());
                pz.setAnger(0);
                assertFalse(pz.isAngry());
                assertFalse(pz.isConverting());
                assertThrows(UnsupportedOperationException.class, pz::getConversionTime);
                assertThrows(UnsupportedOperationException.class, () -> pz.setConversionTime(5));
                return null;
            });
        }
    }
}

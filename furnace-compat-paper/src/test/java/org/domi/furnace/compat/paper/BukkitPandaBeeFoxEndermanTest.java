package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import net.kyori.adventure.util.TriState;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Panda;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper Panda·Bee·Fox·Enderman 멤버. */
class BukkitPandaBeeFoxEndermanTest {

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
    void mobMembers() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Zoo");
            server.tick(3);
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(pos, () -> {
                Location at = new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5);
                Panda p = (Panda) world.spawnEntity(at, EntityType.PANDA);
                p.setAware(false);
                p.setMainGene(Panda.Gene.BROWN);
                p.setHiddenGene(Panda.Gene.BROWN);
                assertEquals(Panda.Gene.BROWN, p.getMainGene());
                assertEquals(Panda.Gene.BROWN, p.getCombinedGene(), "열성 둘이면 겉으로");
                p.setHiddenGene(Panda.Gene.NORMAL);
                assertEquals(Panda.Gene.NORMAL, p.getCombinedGene(), "열성 하나면 숨음");
                assertThrows(IllegalArgumentException.class, () -> p.setMainGene(null));
                p.setSneezeTicks(7);
                assertEquals(7, p.getSneezeTicks());
                p.setEatingTicks(5);
                assertEquals(5, p.getEatingTicks());
                assertTrue(p.isEating());
                p.setUnhappyTicks(9);
                assertEquals(9, p.getUnhappyTicks());
                p.setRolling(true);
                assertTrue(p.isRolling());
                p.setSneezing(true);
                assertTrue(p.isSneezing());
                p.setIsOnBack(true);
                assertTrue(p.isOnBack());
                assertFalse(p.isScared());

                Bee b = (Bee) world.spawnEntity(at, EntityType.BEE);
                b.setAware(false);
                assertNull(b.getHive());
                b.setHive(new Location(world, 3.7, 70, -2.2));
                assertEquals(new Location(world, 3, 70, -3), b.getHive());
                b.setFlower(new Location(world, 1, 64, 1));
                assertEquals(new Location(world, 1, 64, 1), b.getFlower());
                b.setFlower(null);
                assertNull(b.getFlower());
                b.setHasNectar(true);
                assertTrue(b.hasNectar());
                b.setHasStung(true);
                assertTrue(b.hasStung());
                b.setAnger(100);
                assertEquals(100, b.getAnger());
                b.setCannotEnterHiveTicks(40);
                assertEquals(40, b.getCannotEnterHiveTicks());
                assertEquals(TriState.NOT_SET, b.getRollingOverride());
                assertFalse(b.isRolling());
                b.setRollingOverride(TriState.TRUE);
                assertEquals(TriState.TRUE, b.getRollingOverride());
                assertTrue(b.isRolling());
                b.setCropsGrownSincePollination(3);
                assertEquals(3, b.getCropsGrownSincePollination());
                b.setTicksSincePollination(11);
                assertEquals(11, b.getTicksSincePollination());

                Fox f = (Fox) world.spawnEntity(at, EntityType.FOX);
                f.setAware(false);
                f.setFoxType(Fox.Type.SNOW);
                assertEquals(Fox.Type.SNOW, f.getFoxType());
                f.setCrouching(true);
                assertTrue(f.isCrouching());
                f.setSleeping(true);
                assertTrue(f.isSleeping());
                f.setFaceplanted(true);
                assertTrue(f.isFaceplanted());
                f.setInterested(true);
                assertTrue(f.isInterested());
                f.setLeaping(true);
                assertTrue(f.isLeaping());
                f.setDefending(true);
                assertTrue(f.isDefending());
                var tamer = Bukkit.getOfflinePlayer(tp.player().uniqueId());
                assertThrows(IllegalStateException.class, () -> f.setSecondTrustedPlayer(tamer));
                f.setFirstTrustedPlayer(tamer);
                assertEquals(tp.player().uniqueId(), f.getFirstTrustedPlayer().getUniqueId());
                f.setSecondTrustedPlayer(tamer);
                assertThrows(IllegalStateException.class, () -> f.setFirstTrustedPlayer(null));
                f.setSecondTrustedPlayer(null);
                f.setFirstTrustedPlayer(null);
                assertNull(f.getFirstTrustedPlayer());

                Enderman e = (Enderman) world.spawnEntity(at, EntityType.ENDERMAN);
                e.setAware(false);
                assertNull(e.getCarriedBlock());
                e.setCarriedBlock(Bukkit.createBlockData(Material.GRASS_BLOCK));
                assertEquals(Material.GRASS_BLOCK, e.getCarriedBlock().getMaterial());
                e.setCarriedBlock(null);
                assertNull(e.getCarriedBlock());
                e.setScreaming(true);
                assertTrue(e.isScreaming());
                e.setHasBeenStaredAt(true);
                assertTrue(e.hasBeenStaredAt());
                Cow cow = (Cow) world.spawnEntity(at.clone().add(5, 0, 0), EntityType.COW);
                e.teleportTowards(cow);   // 땅이 있으면 옮겨 가고 없으면 false — 던지지 않는다
                assertThrows(IllegalArgumentException.class, () -> e.teleportTowards(null));
                return null;
            });
        }
    }
}

package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LightningStrike;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** World#strikeLightning·strikeLightningEffect — Paper CraftWorld#strikeLightning0(CUSTOM, isEffect). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldLightningTest {

    FurnaceTestServer server;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("Rhea");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()) + 40, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        server.tick(2);
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void strikeAndEffect() {
        Location at = new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5);
        LightningStrike strike = server.onRegion(origin, () -> world.strikeLightning(at));
        assertNotNull(strike);
        assertFalse(server.onRegion(origin, strike::isEffect));
        LightningStrike effect = server.onRegion(origin, () -> world.strikeLightningEffect(at));
        assertTrue(server.onRegion(origin, effect::isEffect));
        assertNotEquals(strike.getUniqueId(), effect.getUniqueId());
        assertThrows(IllegalArgumentException.class, () -> world.strikeLightning(null));
    }
}

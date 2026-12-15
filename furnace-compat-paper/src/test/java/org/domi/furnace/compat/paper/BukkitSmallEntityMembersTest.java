package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 작은 엔티티 Paper 멤버(철골렘·발광오징어·낙타·북극곰·복어·눈사람·스트라이더·집행자·조글린) 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitSmallEntityMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Small");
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
    void booleansAndNumbersRoundTrip() {
        IronGolem golem = spawn(EntityType.IRON_GOLEM);
        GlowSquid squid = spawn(EntityType.GLOW_SQUID);
        Camel camel = spawn(EntityType.CAMEL);
        PolarBear bear = spawn(EntityType.POLAR_BEAR);
        PufferFish puffer = spawn(EntityType.PUFFERFISH);
        Snowman snowman = spawn(EntityType.SNOW_GOLEM);
        Strider strider = spawn(EntityType.STRIDER);
        Vindicator vindicator = spawn(EntityType.VINDICATOR);
        Zoglin zoglin = spawn(EntityType.ZOGLIN);
        try {
            owner(() -> {
                assertFalse(golem.isPlayerCreated());
                golem.setPlayerCreated(true);
                assertTrue(golem.isPlayerCreated());
                assertEquals(0, squid.getDarkTicksRemaining());
                squid.setDarkTicksRemaining(40);
                assertEquals(40, squid.getDarkTicksRemaining());
                assertThrows(IllegalArgumentException.class, () -> squid.setDarkTicksRemaining(-1));
                assertFalse(camel.isDashing());
                camel.setDashing(true);
                assertTrue(camel.isDashing());
                assertFalse(bear.isStanding());
                bear.setStanding(true);
                assertTrue(bear.isStanding());
                assertEquals(0, puffer.getPuffState());
                puffer.setPuffState(2);
                assertEquals(2, puffer.getPuffState());
                assertFalse(snowman.isDerp());
                snowman.setDerp(true);
                assertTrue(snowman.isDerp());
                snowman.setDerp(false);
                assertFalse(snowman.isDerp());
                strider.setShivering(true);
                assertTrue(strider.isShivering());
                assertFalse(vindicator.isJohnny());
                vindicator.setJohnny(true);
                assertTrue(vindicator.isJohnny());
                assertFalse(zoglin.isBaby());
                zoglin.setBaby(true);
                assertTrue(zoglin.isBaby());
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {golem, squid, camel, bear, puffer, snowman, strider, vindicator, zoglin}) e.remove(); return null; });
        }
    }
}

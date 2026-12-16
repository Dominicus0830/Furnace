package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 떠돌이 상인·위더 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityTraderWitherMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("TradeW");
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
    void wanderingTrader() {
        WanderingTrader trader = spawn(EntityType.WANDERING_TRADER);
        try {
            owner(() -> {
                assertTrue(trader.canDrinkPotion());
                assertTrue(trader.canDrinkMilk());
                trader.setCanDrinkPotion(false);
                trader.setCanDrinkMilk(false);
                assertFalse(trader.canDrinkPotion());
                assertFalse(trader.canDrinkMilk());
                trader.setDespawnDelay(1234);
                assertEquals(1234, trader.getDespawnDelay());
                assertNull(trader.getWanderingTowards());
                trader.setWanderingTowards(new Location(world, origin.x() + 3, origin.y(), origin.z() - 2));
                Location at = trader.getWanderingTowards();
                assertEquals(origin.x() + 3, at.getBlockX());
                assertEquals(origin.z() - 2, at.getBlockZ());
                trader.setWanderingTowards(null);
                assertNull(trader.getWanderingTowards());
                return null;
            });
        } finally {
            owner(() -> { trader.remove(); return null; });
        }
    }

    @Test
    void wither() {
        Wither wither = spawn(EntityType.WITHER);
        Pig pig = spawn(EntityType.PIG);
        try {
            owner(() -> {
                assertFalse(wither.canTravelThroughPortals());
                wither.setCanTravelThroughPortals(true);
                assertTrue(wither.canTravelThroughPortals());
                wither.setInvulnerableTicks(55);
                assertEquals(55, wither.getInvulnerableTicks());
                assertEquals(55, wither.getInvulnerabilityTicks());
                assertThrows(IllegalArgumentException.class, () -> wither.setInvulnerabilityTicks(-1));
                wither.setInvulnerabilityTicks(0);
                wither.enterInvulnerabilityPhase();
                assertEquals(220, wither.getInvulnerableTicks());
                assertNull(wither.getTarget(Wither.Head.LEFT));
                wither.setTarget(Wither.Head.LEFT, pig);
                assertEquals(pig.getUniqueId(), wither.getTarget(Wither.Head.LEFT).getUniqueId());
                assertNull(wither.getTarget(Wither.Head.RIGHT));
                wither.setTarget(Wither.Head.LEFT, null);
                assertNull(wither.getTarget(Wither.Head.LEFT));
                assertThrows(IllegalArgumentException.class, () -> wither.getTarget(null));
                assertNotNull(wither.isCharged());
                return null;
            });
        } finally {
            owner(() -> { wither.remove(); pig.remove(); return null; });
        }
    }
}

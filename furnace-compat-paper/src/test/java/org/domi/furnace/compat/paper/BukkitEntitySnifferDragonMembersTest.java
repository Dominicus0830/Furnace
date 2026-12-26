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

/** 스니퍼·엔더 드래곤·무쇼 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntitySnifferDragonMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("SnifDr");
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
    void sniffer() {
        Sniffer sniffer = spawn(EntityType.SNIFFER);
        try {
            owner(() -> {
                assertEquals(Sniffer.State.IDLING, sniffer.getState());
                assertTrue(sniffer.getExploredLocations().isEmpty());
                Location a = new Location(world, origin.x() + 2, origin.y() - 1, origin.z() + 2);
                sniffer.addExploredLocation(a);
                assertEquals(1, sniffer.getExploredLocations().size());
                Location got = sniffer.getExploredLocations().iterator().next();
                assertEquals(a.getBlockX(), got.getBlockX());
                assertEquals(a.getBlockZ(), got.getBlockZ());
                sniffer.removeExploredLocation(a);
                assertTrue(sniffer.getExploredLocations().isEmpty());
                assertThrows(IllegalArgumentException.class, () -> sniffer.addExploredLocation(null));
                assertThrows(IllegalArgumentException.class, () -> sniffer.setState(null));
                sniffer.setState(Sniffer.State.FEELING_HAPPY);
                assertEquals(Sniffer.State.FEELING_HAPPY, sniffer.getState());
                sniffer.canDig();
                sniffer.findPossibleDigLocation();
                return null;
            });
        } finally {
            owner(() -> { sniffer.remove(); return null; });
        }
    }

    @Test
    void dragonAndMooshroom() {
        EnderDragon dragon = spawn(EntityType.ENDER_DRAGON);
        MushroomCow cow = spawn(EntityType.MUSHROOM_COW);
        try {
            owner(() -> {
                dragon.setPhase(EnderDragon.Phase.STRAFING);
                assertEquals(EnderDragon.Phase.STRAFING, dragon.getPhase());
                dragon.setPhase(EnderDragon.Phase.HOVER);
                assertEquals(EnderDragon.Phase.HOVER, dragon.getPhase());
                assertEquals(0, dragon.getDeathAnimationTicks());
                Location def = dragon.getPodium();
                assertEquals(0, def.getBlockX());
                Location p = new Location(world, 10, 70, -5);
                dragon.setPodium(p);
                assertEquals(10, dragon.getPodium().getBlockX());
                assertEquals(-5, dragon.getPodium().getBlockZ());
                dragon.setPodium(null);
                assertEquals(0, dragon.getPodium().getBlockX());

                assertEquals(MushroomCow.Variant.RED, cow.getVariant());
                cow.setVariant(MushroomCow.Variant.BROWN);
                assertEquals(MushroomCow.Variant.BROWN, cow.getVariant());
                assertThrows(IllegalArgumentException.class, () -> cow.setVariant(null));
                assertFalse(cow.hasEffectsForNextStew());
                var speed = org.bukkit.potion.PotionEffectType.SPEED;
                assertTrue(cow.addEffectToNextStew(io.papermc.paper.potion.SuspiciousEffectEntry.create(speed, 100), false));
                assertFalse(cow.addEffectToNextStew(io.papermc.paper.potion.SuspiciousEffectEntry.create(speed, 200), false));
                assertEquals(100, cow.getStewEffects().get(0).duration());
                assertTrue(cow.addEffectToNextStew(io.papermc.paper.potion.SuspiciousEffectEntry.create(speed, 200), true));
                assertEquals(1, cow.getStewEffects().size());
                assertEquals(200, cow.getEffectsForNextStew().get(0).getDuration());
                assertTrue(cow.hasEffectForNextStew(speed));
                assertTrue(cow.removeEffectFromNextStew(speed));
                assertFalse(cow.removeEffectFromNextStew(speed));
                assertFalse(cow.hasEffectsForNextStew());
                cow.setStewEffects(java.util.List.of(io.papermc.paper.potion.SuspiciousEffectEntry.create(org.bukkit.potion.PotionEffectType.NIGHT_VISION, 60)));
                assertTrue(cow.hasEffectForNextStew(org.bukkit.potion.PotionEffectType.NIGHT_VISION));
                cow.clearEffectsForNextStew();
                assertTrue(cow.getStewEffects().isEmpty());
                assertThrows(IllegalArgumentException.class, () -> cow.addEffectToNextStew((io.papermc.paper.potion.SuspiciousEffectEntry) null, true));
                return null;
            });
        } finally {
            owner(() -> { dragon.remove(); cow.remove(); return null; });
        }
    }
}

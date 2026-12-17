package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.entity.RangedEntity;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper RangedEntity(원거리 공격 몹 9종) 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityRangedMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McRanged");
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
    <T extends Entity> T spawn(EntityType type, int dx) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5 + dx, origin.y(), origin.z() + 0.5), type));
    }

    int count(Class<? extends Entity> c) {
        return owner(() -> world.getNearbyEntities(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), 20, 20, 20, c::isInstance).size());
    }

    @Test
    void nineKindsAreRangedEntities() {
        EntityType[] types = {EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.BOGGED, EntityType.WITHER, EntityType.WITCH,
                EntityType.SNOW_GOLEM, EntityType.PIGLIN, EntityType.ILLUSIONER, EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.DROWNED, EntityType.PILLAGER};
        for (EntityType t : types) {
            Entity e = spawn(t, 0);
            try {
                assertInstanceOf(RangedEntity.class, e, t.name());
                assertInstanceOf(com.destroystokyo.paper.entity.CraftRangedEntity.class, e, t.name());
            } finally { owner(() -> { e.remove(); return null; }); }
        }
    }

    @Test
    void chargingAttackMirrorsAggressive() {
        Skeleton s = spawn(EntityType.SKELETON, 0);
        try {
            owner(() -> { s.setChargingAttack(true); return null; });
            assertTrue(owner(s::isAggressive));
            owner(() -> { s.setChargingAttack(false); return null; });
            assertFalse(owner(s::isAggressive));
        } finally { owner(() -> { s.remove(); return null; }); }
    }

    @Test
    void skeletonShootsAnArrow() {
        Skeleton s = spawn(EntityType.SKELETON, 0);
        Pig target = spawn(EntityType.PIG, 4);
        try {
            int before = count(Arrow.class);
            owner(() -> { s.rangedAttack(target, 1.0F); return null; });
            assertEquals(before + 1, count(Arrow.class));
        } finally { owner(() -> { s.remove(); target.remove(); return null; }); }
    }

    @Test
    void snowmanThrowsASnowball() {
        Snowman s = spawn(EntityType.SNOW_GOLEM, 0);
        Pig target = spawn(EntityType.PIG, 4);
        try {
            int before = count(Snowball.class);
            owner(() -> { s.rangedAttack(target, 1.0F); return null; });
            assertEquals(before + 1, count(Snowball.class));
        } finally { owner(() -> { s.remove(); target.remove(); return null; }); }
    }

    @Test
    void witchThrowsAPotion() {
        Witch w = spawn(EntityType.WITCH, 0);
        Pig target = spawn(EntityType.PIG, 4);
        try {
            int before = count(ThrownPotion.class);
            owner(() -> { w.rangedAttack(target, 1.0F); return null; });
            assertEquals(before + 1, count(ThrownPotion.class));
        } finally { owner(() -> { w.remove(); target.remove(); return null; }); }
    }
}

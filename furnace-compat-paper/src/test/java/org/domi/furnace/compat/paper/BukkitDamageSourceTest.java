package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** DamageSource·DamageType·DamageEffect API 와 damage(double, DamageSource). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitDamageSourceTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("DmgSrc");
        server.tick(3);
        server.awaitPlayersTicking();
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
    void damageWithSource() {
        Cow cow = spawn(EntityType.COW);
        Zombie z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                double before = cow.getHealth();
                cow.damage(2.0, z);
                assertEquals(before - 2.0, cow.getHealth(), 1e-6);
                var hit = (org.domi.furnace.server.entity.LivingEntity) server.internals().world().regionizer().ownerOf(origin.chunkX(), origin.chunkZ()).level().entities().get(cow.getUniqueId());
                assertEquals(z.getUniqueId(), ((org.domi.furnace.server.entity.Entity) hit.getLastHurtByMob()).uuid(), "때린 엔티티를 피해 원인으로 넘긴다(mobAttack)");
                return null;
            });
        } finally {
            owner(() -> { cow.remove(); z.remove(); return null; });
        }
    }
}

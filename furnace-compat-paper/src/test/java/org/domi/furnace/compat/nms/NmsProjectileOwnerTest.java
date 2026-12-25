package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.domi.furnace.api.world.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.projectiles.ProjectileSource;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** NMS shim: {@code Projectile#setOwner}·{@code AbstractArrow#setOwner(entity, resetPickup)} — 월드 밖에서 정한 주인은 넣을 때 서버로, 월드 안에서는 바로. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsProjectileOwnerTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftPlayer owner;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Archer");
        server.tick(3);
        owner = (CraftPlayer) Compat.player(tp.player());
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 2);
        level = ((CraftWorld) owner.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    @Test
    void ownerSetBeforeAddingSurvivesAndPlayerOwnerAllowsPickup() {
        Entity arrow = on(() -> {
            Entity n = EntityType.ARROW.create(level, EntitySpawnReason.COMMAND);
            n.absMoveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0, 0);
            ((AbstractArrow) n).setOwner(owner.getHandle());
            assertTrue(level.moonrise$getEntityLookup().addNewEntity(n));
            return n;
        });
        ProjectileSource shooter = on(() -> ((org.bukkit.entity.Arrow) arrow.getBukkitEntity()).getShooter());
        assertSame(owner, shooter);
        on(() -> { arrow.getBukkitEntity().remove(); return null; });
    }

    @Test
    void ownerSetInTheWorldAndNullIsIgnored() {
        Entity arrow = on(() -> {
            Entity n = EntityType.ARROW.create(level, EntitySpawnReason.COMMAND);
            n.absMoveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0, 0);
            assertTrue(level.moonrise$getEntityLookup().addNewEntity(n));
            return n;
        });
        on(() -> { ((AbstractArrow) arrow).setOwner(null); return null; });
        assertNull(on(() -> ((org.bukkit.entity.Arrow) arrow.getBukkitEntity()).getShooter()));
        on(() -> { ((AbstractArrow) arrow).setOwner(owner.getHandle(), false); return null; });
        assertEquals(owner, on(() -> ((org.bukkit.entity.Arrow) arrow.getBukkitEntity()).getShooter()));
        on(() -> { arrow.getBukkitEntity().remove(); return null; });
    }
}

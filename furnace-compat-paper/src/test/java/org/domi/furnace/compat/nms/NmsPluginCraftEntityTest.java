package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.entity.CraftZombie;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 플러그인이 Paper 생성자 {@code CraftX(server, entity)} 로 만든 Bukkit 객체: 원래 객체와 같은 엔티티를 보고 저장 값·길찾기가 이어진다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsPluginCraftEntityTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Twin");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 2);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(at, task); }

    Zombie zombie() {
        Zombie z = on(() -> {
            Zombie e = (Zombie) EntityType.ZOMBIE.create(level);
            e.setPos(at.x() + 0.5, at.y(), at.z() + 0.5);
            level.addFreshEntity(e);
            return e;
        });
        server.tick(2);
        return z;
    }

    @Test
    void constructorObjectSharesTheEntity() {
        Zombie z = zombie();
        CraftEntity original = z.getBukkitEntity();
        on(() -> {
            CraftZombie made = new CraftZombie(CraftServer.INSTANCE, z);
            assertNotSame(original, made);
            assertEquals(original, made);
            assertSame(z, made.getHandle());
            assertSame(original.getPersistentDataContainer(), made.getPersistentDataContainer());
            made.setCustomName("twin");
            assertEquals("twin", original.getCustomName());
            assertNotNull(made.getPathfinder());
            assertSame(original, new com.destroystokyo.paper.entity.PaperPathfinder(z).getEntity());
            assertSame(original, CraftEntity.getEntity(CraftServer.INSTANCE, z));
            return null;
        });
    }

    @Test
    void constructorObjectBeforeTheEntityIsAddedFollowsIt() {
        Zombie z = on(() -> {
            Zombie e = (Zombie) EntityType.ZOMBIE.create(level);
            e.setPos(at.x() + 0.5, at.y(), at.z() + 0.5);
            return e;
        });
        CraftZombie made = on(() -> new CraftZombie(CraftServer.INSTANCE, z));
        on(() -> level.addFreshEntity(z));
        server.tick(2);
        on(() -> {
            assertEquals(z.getBukkitEntity().getLocation(), made.getLocation());
            org.junit.jupiter.api.Assertions.assertTrue(made.isValid());
            return null;
        });
    }

    @Test
    void playerMembers() {
        CraftPlayer p = (CraftPlayer) Compat.player(tp.player());
        p.setFirstPlayed(1234L);
        assertEquals(1234L, p.getFirstPlayed());
        p.setResourcePackStatus(org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DECLINED);
        assertEquals(org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DECLINED, p.getResourcePackStatus());
        p.updateScaledHealth(false);
        p.disconnect("test");
    }
}

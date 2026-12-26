package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.EntityDamageEvent;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.OrderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Entity#getLastDamageCause / setLastDamageCause — 피해 이벤트를 듣는 처리기가 없어도 Paper 처럼 남는다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityLastDamageTest {

    FurnaceTestServer server;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() throws Exception {
        // OrderPlugin 은 피해 이벤트를 듣지 않는다
        var jar = Jars.bukkit(java.nio.file.Files.createTempDirectory("lastdmg").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, OrderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("LastDmg");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void recordedWithoutAnyListenerAndSettable() {
        Cow cow = (Cow) server.onRegion(origin, () -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.COW));
        try {
            assertNull(cow.getLastDamageCause());
            var handle = ((org.bukkit.craftbukkit.entity.CraftEntity) cow).furnaceHandle();
            server.api().events().call(new org.domi.furnace.api.event.entity.EntityDamageEvent(handle, "minecraft:fall", 3f));
            var last = cow.getLastDamageCause();
            assertNotNull(last);
            assertEquals(EntityDamageEvent.DamageCause.FALL, last.getCause());
            assertSame(cow, last.getEntity());
            assertEquals(org.bukkit.damage.DamageType.FALL, last.getDamageSource().getDamageType());
            assertNull(last.getDamageSource().getDirectEntity());
            var mine = new EntityDamageEvent(cow, EntityDamageEvent.DamageCause.CUSTOM, 1.0);
            cow.setLastDamageCause(mine);
            assertSame(mine, cow.getLastDamageCause());
            cow.setLastDamageCause(null);
            assertNull(cow.getLastDamageCause());
        } finally {
            server.onRegion(origin, () -> { cow.remove(); return null; });
        }
    }

    @Test
    void spawnReasonIsKept() {
        Cow cow = (Cow) server.onRegion(origin, () -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.COW));
        try {
            assertEquals(org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, server.onRegion(origin, cow::getEntitySpawnReason));
            assertFalse(server.onRegion(origin, cow::fromMobSpawner));
            server.onRegion(origin, cow::isTicking);
        } finally {
            server.onRegion(origin, () -> { cow.remove(); return null; });
        }
    }

    @Test
    void originIsTheSpawnLocationAndSourceLocFollowsIt() {
        var at = new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5);
        var tnt = (org.bukkit.entity.TNTPrimed) server.onRegion(origin, () -> world.spawnEntity(at, EntityType.PRIMED_TNT));
        var sand = (org.bukkit.entity.FallingBlock) server.onRegion(origin, () -> world.spawnEntity(at, EntityType.FALLING_BLOCK));
        try {
            var o = server.onRegion(origin, tnt::getOrigin);
            assertNotNull(o);
            assertEquals(at.getX(), o.getX());
            assertEquals(at.getY(), o.getY());
            assertEquals(at.getZ(), o.getZ());
            assertEquals(world, o.getWorld());
            assertEquals(o, server.onRegion(origin, tnt::getSourceLoc));
            assertEquals(at.getX(), server.onRegion(origin, sand::getSourceLoc).getX());
            // 옮겨도 처음 자리는 그대로
            server.onRegion(origin, () -> tnt.teleport(at.clone().add(3, 0, 0)));
            assertEquals(at.getX(), server.onRegion(origin, tnt::getOrigin).getX());
        } finally {
            server.onRegion(origin, () -> { tnt.remove(); sand.remove(); return null; });
        }
    }

    /** Paper 는 모든 처리기가 끝난 뒤 기록한다 — 다른 MONITOR 처리기는 아직 이전 값을 본다. */
    @Test
    void monitorHandlersStillSeeThePreviousCause() {
        Cow cow = (Cow) server.onRegion(origin, () -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.COW));
        var seen = new java.util.concurrent.atomic.AtomicReference<Object>("unset");
        var listener = new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
            public void on(EntityDamageEvent e) { seen.set(e.getEntity().getLastDamageCause()); }
        };
        var plugin = Bukkit.getPluginManager().getPlugin("Order");
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        try {
            var handle = ((org.bukkit.craftbukkit.entity.CraftEntity) cow).furnaceHandle();
            server.api().events().call(new org.domi.furnace.api.event.entity.EntityDamageEvent(handle, "minecraft:fall", 3f));
            assertNull(seen.get());
            assertNotNull(cow.getLastDamageCause());
        } finally {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            server.onRegion(origin, () -> { cow.remove(); return null; });
        }
    }

    @Test
    void playerOriginIsWhereTheyJoined() {
        var p = Bukkit.getPlayerExact("LastDmg");
        assertNotNull(p);
        var o = p.getOrigin();
        assertNotNull(o);
        assertEquals(world, o.getWorld());
    }

    /** Paper NBT: Paper.Origin(실수 3개) + Paper.OriginWorld(UUID 정수 4개). 월드 UID 는 서버 식과 CraftWorld.uidOf 가 같아야 한다. */
    @Test
    void originWorldUidIsTheSameAsCraftWorldUid() {
        assertEquals(world.getUID(), org.domi.furnace.server.entity.OriginWorld.uid(world.getKey().toString()));
        var nbt = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        org.domi.furnace.server.entity.OriginWorld.write(nbt, world.getUID());
        assertEquals(4, nbt.getIntArray("Paper.OriginWorld").length);
        assertEquals(world.getUID(), org.domi.furnace.server.entity.OriginWorld.read(nbt));
        assertNull(org.domi.furnace.server.entity.OriginWorld.read(new org.domi.furnace.server.net.io.nbt.NbtCompound()));
    }

    @Test
    void cancelledDamageIsNotRecorded() {
        Cow cow = (Cow) server.onRegion(origin, () -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.COW));
        try {
            var handle = ((org.bukkit.craftbukkit.entity.CraftEntity) cow).furnaceHandle();
            var sub = server.api().events().subscribe(server.plugin("Order"), org.domi.furnace.api.event.entity.EntityDamageEvent.class,
                    org.domi.furnace.api.event.EventPriority.HIGH, false, e -> e.setCancelled(true));
            try {
                server.api().events().call(new org.domi.furnace.api.event.entity.EntityDamageEvent(handle, "minecraft:fall", 3f));
            } finally {
                sub.unsubscribe();
            }
            assertNull(cow.getLastDamageCause());
        } finally {
            server.onRegion(origin, () -> { cow.remove(); return null; });
        }
    }
}

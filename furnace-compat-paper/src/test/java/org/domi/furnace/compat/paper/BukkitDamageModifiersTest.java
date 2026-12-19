package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.OrderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** 실제 서버에서: Bukkit 처리기가 본 단계 값과, 처리기가 단계를 직접 바꾼 값이 몹 체력에 들어가는가(Paper 1.21.1 규칙). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitDamageModifiersTest {

    FurnaceTestServer server;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() throws Exception {
        var jar = Jars.bukkit(java.nio.file.Files.createTempDirectory("dmgmod").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, OrderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        var tp = server.join("DmgMod");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    private float hurtCow(java.util.function.Consumer<EntityDamageEvent> handler, java.util.List<EntityDamageEvent> seen) {
        Cow cow = (Cow) server.onRegion(origin, () -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.COW));
        var listener = new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void on(EntityDamageEvent e) {
                if (e.getEntity() != cow) return;
                seen.add(e);
                handler.accept(e);
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, Bukkit.getPluginManager().getPlugin("Order"));
        try {
            server.onRegion(origin, () -> { cow.damage(4.0); return null; });
            return (float) (double) server.onRegion(origin, cow::getHealth);
        } finally {
            org.bukkit.event.HandlerList.unregisterAll(listener);
            server.onRegion(origin, () -> { cow.remove(); return null; });
        }
    }

    @Test
    void handlersSeeVanillaStagesAndUnchangedDamageIsVanilla() {
        var seen = new java.util.ArrayList<EntityDamageEvent>();
        float hp = hurtCow(e -> {}, seen);
        assertEquals(1, seen.size());
        var e = seen.get(0);
        assertEquals(4.0, e.getDamage());
        assertEquals(4.0, e.getFinalDamage(), 1e-9, "방어구·효과 없는 소: 단계가 줄이지 않는다");
        assertFalse(e.isApplicable(DamageModifier.BLOCKING), "몹에는 BLOCKING 이 없다(Paper)");
        assertTrue(e.isApplicable(DamageModifier.ARMOR));
        assertNotNull(e.getDamageSource());
        assertEquals(6.0F, hp, 1e-5F);
    }

    @Test
    void directlyChangedStageReachesHealth() {
        var seen = new java.util.ArrayList<EntityDamageEvent>();
        float hp = hurtCow(e -> e.setDamage(DamageModifier.MAGIC, -1.0), seen);
        assertEquals(3.0, seen.get(0).getFinalDamage(), 1e-9);
        assertEquals(7.0F, hp, 1e-5F, "체력 10 - (4 - 1)");
    }

    @Test
    void baseChangeMovesTheStagesAndReachesHealth() {
        var seen = new java.util.ArrayList<EntityDamageEvent>();
        float hp = hurtCow(e -> e.setDamage(2.5), seen);
        assertEquals(2.5, seen.get(0).getFinalDamage(), 1e-9);
        assertEquals(7.5F, hp, 1e-5F);
    }
}

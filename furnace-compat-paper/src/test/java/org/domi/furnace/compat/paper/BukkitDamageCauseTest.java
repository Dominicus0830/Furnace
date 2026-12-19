package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.OrderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Furnace 피해 이벤트 → Bukkit 피해 이벤트의 종류·DamageCause·때린 쪽이 Paper CraftEventFactory.handleEntityDamageEvent 갈래와 같은가. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitDamageCauseTest {

    FurnaceTestServer server;
    org.domi.furnace.api.entity.Player player;
    Entity pig, arrow, tnt, potion;
    final List<EntityDamageEvent> seen = new ArrayList<>();
    String world;

    @BeforeAll
    void start() throws Exception {
        var jar = Jars.bukkit(java.nio.file.Files.createTempDirectory("dmgcause").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, OrderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        player = server.join("DmgCause").player();
        server.tick(3);
        world = player.location().world();
        pig = server.await(server.overworld().spawnEntity("minecraft:pig", player.location()));
        arrow = server.await(server.overworld().spawnEntity("minecraft:arrow", player.location()));
        tnt = server.await(server.overworld().spawnEntity("minecraft:tnt", player.location()));
        potion = server.await(server.overworld().spawnEntity("minecraft:potion", player.location()));
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void on(EntityDamageEvent e) { seen.add(e); }
        }, Bukkit.getPluginManager().getPlugin("Order"));
    }

    @AfterAll
    void stop() { server.close(); }

    private EntityDamageEvent fire(String type, Entity direct, Entity causing, BlockPos block, BlockPos statePos, BlockData state, Entity custom, int flags) {
        seen.clear();
        var ev = new org.domi.furnace.api.event.entity.EntityDamageEvent(pig, type, 2.0F, null, direct, causing)
                .withSource(world, block, statePos, state, custom, flags);
        server.api().events().call(ev);
        assertEquals(1, seen.size(), type);
        return seen.get(0);
    }

    private EntityDamageEvent fire(String type, Entity direct, int flags) { return fire(type, direct, direct, null, null, null, null, flags); }

    @Test
    void blockDamageIsByBlockWithTheBlock() {
        var at = new BlockPos(0, 64, 0);
        var e = fire("minecraft:cactus", null, null, at, null, null, null, 0);
        var b = assertInstanceOf(EntityDamageByBlockEvent.class, e);
        assertEquals(DamageCause.CONTACT, e.getCause());
        assertEquals(0, b.getDamager().getX());
        assertEquals(64, b.getDamager().getY());
        assertNull(b.getDamagerBlockState());
        assertEquals(DamageCause.HOT_FLOOR, fire("minecraft:hot_floor", null, null, at, null, null, null, 0).getCause());
        assertEquals(DamageCause.CAMPFIRE, fire("minecraft:campfire", null, null, at, null, null, null, 0).getCause());
        assertEquals(DamageCause.MAGIC, fire("minecraft:magic", null, null, at, null, null, null, 0).getCause(), "전달체");
    }

    @Test
    void voidLavaAndBlockExplosionAreByBlockEvenWithoutABlock() {
        var lava = assertInstanceOf(EntityDamageByBlockEvent.class, fire("minecraft:lava", null, 0));
        assertEquals(DamageCause.LAVA, lava.getCause());
        assertNull(lava.getDamager());
        assertEquals(DamageCause.VOID, assertInstanceOf(EntityDamageByBlockEvent.class, fire("minecraft:out_of_world", null, 0)).getCause());
        var bed = assertInstanceOf(EntityDamageByBlockEvent.class, fire("minecraft:bad_respawn_point", null, null, null, new BlockPos(1, 64, 1),
                BlockData.of("minecraft:red_bed"), null, org.domi.furnace.api.event.entity.EntityDamageEvent.EXPLOSION));
        assertEquals(DamageCause.BLOCK_EXPLOSION, bed.getCause());
        assertNull(bed.getDamager(), "Paper: 침대 폭발은 블록 없이 상태만");
        assertEquals(org.bukkit.Material.RED_BED, bed.getDamagerBlockState().getType());
    }

    @Test
    void entityDamageFollowsThePaperTree() {
        int explosion = org.domi.furnace.api.event.entity.EntityDamageEvent.EXPLOSION;
        assertEquals(DamageCause.BLOCK_EXPLOSION, fire("minecraft:explosion", tnt, explosion).getCause(), "점화된 TNT");
        assertEquals(DamageCause.ENTITY_EXPLOSION, fire("minecraft:explosion", pig, explosion).getCause());
        assertEquals(DamageCause.ENTITY_EXPLOSION, fire("minecraft:fireworks", pig, explosion).getCause(), "폭죽도 #is_explosion");
        var shot = assertInstanceOf(EntityDamageByEntityEvent.class, fire("minecraft:arrow", arrow, null, null, null, null, null,
                org.domi.furnace.api.event.entity.EntityDamageEvent.CRITICAL));
        assertEquals(DamageCause.PROJECTILE, shot.getCause());
        assertTrue(shot.isCritical());
        assertEquals(DamageCause.MAGIC, fire("minecraft:indirect_magic", potion, 0).getCause(), "던진 물약");
        assertEquals(DamageCause.ENTITY_SWEEP_ATTACK, fire("minecraft:player_attack", player, org.domi.furnace.api.event.entity.EntityDamageEvent.SWEEP).getCause());
        assertEquals(DamageCause.ENTITY_ATTACK, fire("minecraft:player_attack", player, 0).getCause());
        assertEquals(DamageCause.THORNS, fire("minecraft:thorns", player, 0).getCause());
        var bolt = assertInstanceOf(EntityDamageByEntityEvent.class, fire("minecraft:lightning_bolt", null, null, null, null, null, pig, 0));
        assertEquals(DamageCause.LIGHTNING, bolt.getCause());
        assertEquals(pig.uniqueId(), bolt.getDamager().getUniqueId(), "customEventDamager");
        var noDirect = fire("minecraft:mob_attack", null, player, null, null, null, null, 0);
        assertFalse(noDirect instanceof EntityDamageByEntityEvent, "Paper: 원인만 있고 직접 엔티티가 없으면 때린 쪽 없음");
        assertEquals(DamageCause.CUSTOM, noDirect.getCause());
    }

    @Test
    void environmentCausesUseThePaperFlags() {
        assertEquals(DamageCause.POISON, fire("minecraft:magic", null, org.domi.furnace.api.event.entity.EntityDamageEvent.POISON).getCause());
        assertEquals(DamageCause.MAGIC, fire("minecraft:magic", null, 0).getCause());
        // 눈골렘 녹음은 on_fire+녹음 표시 — Paper 갈래는 on_fire 를 먼저 보므로 MELTING 이 아니라 FIRE_TICK
        assertEquals(DamageCause.FIRE_TICK, fire("minecraft:on_fire", null, org.domi.furnace.api.event.entity.EntityDamageEvent.MELTING).getCause());
        assertEquals(DamageCause.FIRE_TICK, fire("minecraft:on_fire", null, 0).getCause());
        assertEquals(DamageCause.FALL, fire("minecraft:fall", null, 0).getCause());
        assertEquals(DamageCause.KILL, fire("minecraft:generic_kill", null, 0).getCause());
        assertEquals(DamageCause.CUSTOM, fire("minecraft:generic", null, 0).getCause());
    }
}

// EntityPotionEffectEvent(Paper CraftEventFactory.callEntityPotionEffectChangeEvent): 몹과 플레이어의 효과 걸기·바꾸기·지우기·끝남이
// Paper 의 원인·동작·override 로 오고, 취소·override 변경이 결과에 반영되며, 효과를 돌리는 중의 변경은 큐에 모였다 처리된다(Paper isTickingEffects).
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Action;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.entity.PlayerVitals;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PotionEffectEventTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        plugin.setEnabled(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    private void on(java.util.function.Consumer<EntityPotionEffectEvent> h) {
        host.eventsImpl().subscribe(plugin, EntityPotionEffectEvent.class, h);
    }

    private static String line(EntityPotionEffectEvent e) {
        return e.cause() + ":" + e.action() + ":" + e.modifiedType() + ":" + (e.oldEffect() == null ? "-" : e.oldEffect().amplifier()) + ">"
                + (e.newEffect() == null ? "-" : e.newEffect().amplifier()) + ":" + e.override();
    }

    private Cow cow(Region r) {
        Cow c = new Cow(r.level(), r.level().nextEntityId());
        c.moveTo(8, -50, 8, 0, 0);
        r.level().addFreshEntity(c);
        return c;
    }

    @Test
    void mobAddChangeCancelAndOverride() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(e -> {
            log.add(line(e));
            if (e.modifiedType().equals("minecraft:poison")) e.setCancelled(true);
            if (e.modifiedType().equals("minecraft:speed") && e.action() == Action.CHANGED) e.override(false);
        });
        Object[] res = at(r -> {
            Cow c = cow(r);
            boolean poison = c.addEffect(new MobEffectInstance(MobEffect.POISON, 100, 0), Cause.ATTACK);
            boolean speed = c.addEffect(new MobEffectInstance(MobEffect.SPEED, 100, 0), Cause.BEACON);
            boolean stronger = c.addEffect(new MobEffectInstance(MobEffect.SPEED, 100, 2), Cause.BEACON);   // 덮을 만하지만 플러그인이 막는다
            boolean weaker = c.addEffect(new MobEffectInstance(MobEffect.STRENGTH, 100, 1));                 // 원인 없는 꼴은 UNKNOWN
            boolean same = c.addEffect(new MobEffectInstance(MobEffect.STRENGTH, 50, 0));                    // 약하고 짧다: override 거짓
            return new Object[] {poison, c.hasEffect(MobEffect.POISON), speed, stronger, c.getEffect(MobEffect.SPEED).amplifier(), weaker, same};
        });
        assertEquals(List.of(
                "ATTACK:ADDED:minecraft:poison:->0:false",
                "BEACON:ADDED:minecraft:speed:->0:false",
                "BEACON:CHANGED:minecraft:speed:0>2:true",
                "UNKNOWN:ADDED:minecraft:strength:->1:false",
                "UNKNOWN:CHANGED:minecraft:strength:1>0:false"), log);
        assertFalse((Boolean) res[0], "취소하면 false");
        assertFalse((Boolean) res[1], "취소하면 걸리지 않는다");
        assertTrue((Boolean) res[2]);
        assertFalse((Boolean) res[3], "override 를 끄면 바뀌지 않는다");
        assertEquals(0, res[4], "증폭 그대로");
        assertTrue((Boolean) res[5]);
        assertFalse((Boolean) res[6]);
    }

    @Test
    void effectTickCancelKeepsHealth() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        var block = new java.util.concurrent.atomic.AtomicBoolean(true);
        host.eventsImpl().subscribe(plugin, org.domi.furnace.api.event.entity.EntityEffectTickEvent.class, e -> {
            log.add(e.effect() + ":" + e.amplifier());
            if (block.get()) e.setCancelled(true);
        });
        float[] res = at(r -> {
            Cow c = cow(r);
            c.setHealth(5);
            c.addEffect(new MobEffectInstance(MobEffect.REGENERATION, 100, 5));   // 증폭 5 면 매 틱 일한다
            c.baseTick();
            float cancelled = c.health();
            block.set(false);
            c.baseTick();
            return new float[] {cancelled, c.health()};
        });
        assertEquals(List.of("minecraft:regeneration:5", "minecraft:regeneration:5"), log);
        assertEquals(5.0F, res[0], "취소하면 이번 적용을 건너뛴다");
        assertEquals(6.0F, res[1]);
    }

    @Test
    void mobRemoveClearAndCancelledClearKeepsEffect() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(e -> {
            if (e.action() == Action.ADDED) return;
            log.add(line(e));
            if (e.action() == Action.CLEARED && e.modifiedType().equals("minecraft:speed")) e.setCancelled(true);
        });
        Object[] res = at(r -> {
            Cow c = cow(r);
            c.addEffect(new MobEffectInstance(MobEffect.POISON, 100, 0));
            c.addEffect(new MobEffectInstance(MobEffect.SPEED, 100, 0));
            c.addEffect(new MobEffectInstance(MobEffect.STRENGTH, 100, 0));
            boolean removed = c.removeEffect(MobEffect.POISON, Cause.MILK);
            int had = c.removeAllEffects(Cause.MILK);
            return new Object[] {removed, had, c.hasEffect(MobEffect.SPEED), c.hasEffect(MobEffect.STRENGTH)};
        });
        assertEquals(List.of(
                "MILK:REMOVED:minecraft:poison:0>-:true",
                "MILK:CLEARED:minecraft:speed:0>-:true",
                "MILK:CLEARED:minecraft:strength:0>-:true"), log);
        assertTrue((Boolean) res[0]);
        assertEquals(1, res[1], "지운 효과 수(취소된 것은 빼고)");
        assertTrue((Boolean) res[2], "취소된 효과는 남는다");
        assertFalse((Boolean) res[3]);
    }

    @Test
    void mobExpirationFiresAndChangesDuringTickAreQueued() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        Cow[] holder = new Cow[1];
        int[] cancelLeft = {1};
        on(e -> {
            log.add(line(e));
            if (e.cause() == Cause.EXPIRATION && cancelLeft[0]-- > 0) {
                e.setCancelled(true);   // 한 번은 끝남을 막는다 — 다음 틱에 또 끝나 다시 온다
                return;
            }
            if (e.cause() == Cause.EXPIRATION) {
                // 효과를 돌리는 중: 바로 걸리지 않고 큐에 들어가(true) 다 돈 뒤 그 원인으로 걸린다
                log.add("queued:" + holder[0].addEffect(new MobEffectInstance(MobEffect.SPEED, 40, 1), Cause.ATTACK)
                        + ":" + holder[0].hasEffect(MobEffect.SPEED));
            }
        });
        boolean[] res = at(r -> {
            Cow c = cow(r);
            holder[0] = c;
            c.addEffect(new MobEffectInstance(MobEffect.GLOWING, 1, 0), Cause.PLUGIN);
            for (int i = 0; i < 4 && (c.hasEffect(MobEffect.GLOWING) || !c.hasEffect(MobEffect.SPEED)); i++) c.baseTick();
            return new boolean[] {c.hasEffect(MobEffect.GLOWING), c.hasEffect(MobEffect.SPEED)};
        });
        assertEquals(List.of(
                "PLUGIN:ADDED:minecraft:glowing:->0:false",
                "EXPIRATION:REMOVED:minecraft:glowing:0>-:true",
                "EXPIRATION:REMOVED:minecraft:glowing:0>-:true",
                "queued:true:false",
                "ATTACK:ADDED:minecraft:speed:->1:false"), log);
        assertFalse(res[0], "두 번째 끝남은 지운다");
        assertTrue(res[1], "큐의 걸기는 틱 끝에 처리된다");
    }

    @Test
    void mobDeathFiresClearedWithDeathCause() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(e -> {
            if (e.action() == Action.ADDED) return;
            log.add(line(e));
            e.setCancelled(true);   // 죽음 지우기는 취소와 상관없이 비운다(Paper)
        });
        boolean left = at(r -> {
            Cow c = cow(r);
            c.addEffect(new MobEffectInstance(MobEffect.SPEED, 100, 0));
            c.remove(org.domi.furnace.server.entity.Entity.RemovalReason.KILLED);
            return c.hasEffect(MobEffect.SPEED);
        });
        assertEquals(List.of("DEATH:CLEARED:minecraft:speed:0>-:true"), log);
        assertFalse(left);
    }

    private Player player() {
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new EmbeddedChannel());
        p.inventory(new PlayerInventory());
        p.vitals().env(core.vitalsEnv());
        p.applyMove(8, -60, 8, 0, 0, true);
        return p;
    }

    @Test
    void playerAddCancelClearAndExpiration() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        on(e -> {
            log.add(line(e));
            if (e.modifiedType().equals("minecraft:poison")) e.setCancelled(true);
            if (e.action() == Action.CLEARED && e.modifiedType().equals("minecraft:speed")) e.setCancelled(true);
        });
        Player p = player();
        PlayerVitals v = p.vitals();
        assertFalse(v.addEffect(new MobEffectInstance(MobEffect.POISON, 100, 0), Cause.POTION_SPLASH));
        assertNull(v.getEffect(MobEffect.POISON));
        assertTrue(v.addEffect(new MobEffectInstance(MobEffect.SPEED, 100, 0), Cause.BEACON));
        assertTrue(v.addEffect(new MobEffectInstance(MobEffect.GLOWING, 1, 0), Cause.COMMAND));
        var dry = new PlayerVitals.Surroundings(true, false, false, false, null, false, -64);
        for (int i = 0; i < 3 && v.getEffect(MobEffect.GLOWING) != null; i++) v.tick(dry);
        assertNull(v.getEffect(MobEffect.GLOWING), "끝난 효과는 이벤트 뒤 지워진다");
        assertEquals(0, v.removeAllEffects(Cause.DEATH));
        assertNotNull(v.getEffect(MobEffect.SPEED), "취소된 효과는 남는다(Paper 리스폰 reset 과 같다)");
        assertEquals(List.of(
                "POTION_SPLASH:ADDED:minecraft:poison:->0:false",
                "BEACON:ADDED:minecraft:speed:->0:false",
                "COMMAND:ADDED:minecraft:glowing:->0:false",
                "EXPIRATION:REMOVED:minecraft:glowing:0>-:true",
                "DEATH:CLEARED:minecraft:speed:0>-:true"), log);
    }
}

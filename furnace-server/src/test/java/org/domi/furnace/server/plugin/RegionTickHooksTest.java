// region 틱 걸개 1묶음: RegionTickStartEvent·RegionTickEndEvent 가 그 region 스레드에서 차례대로 불리고, 보기(RegionTick)는 그 틱 안에서만 답한다.
// 엔티티별 늘 활성(Entity#setAlwaysTickActive)은 활성 범위 밖이어도 제 틱을 돌게 한다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.domi.furnace.api.event.server.RegionTickEndEvent;
import org.domi.furnace.api.event.server.RegionTickStartEvent;
import org.domi.furnace.api.world.RegionTick;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.config.EntityActivationSettings;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.EntityActivation;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegionTickHooksTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();
    /** 시험이 region 작업 안에서 직접 부른 틱인가(그 region 스레드만 쓰고 읽는다 — 같은 region 은 한 스레드씩). */
    private volatile boolean recording;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.gameRules().set("doMobSpawning", 0);
        core.setSimulationDistance(10);
        core.world().viewDistance(10);
        plugin.setEnabled(true);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        EntityActivationSettings.install(EntityActivationSettings.OFF);
        core.tickState().setFrozen(false);
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <T> T onRegion(java.util.function.Function<Region, T> fn) throws Exception {
        return core.world().submitAtChunk(C00, fn::apply).get(60, TimeUnit.SECONDS);
    }

    @Test
    void noSubscribersMeansNoHook() {
        assertFalse(core.world().levelServices().gameEvents().wantsRegionTick(), "구독자가 없으면 region 틱은 걸개를 부르지 않는다");
    }

    /** 시작 → 끝 차례, 같은 region 스레드, 보기 값(차원·구역·청크 수·진행 여부·플레이어). */
    @Test
    void startAndEndFireOnTheRegionThreadInOrder() throws Exception {
        List<String> log = new CopyOnWriteArrayList<>();
        AtomicReference<RegionTick> kept = new AtomicReference<>();
        host.eventsImpl().subscribe(plugin, RegionTickStartEvent.class, e -> {
            if (!recording) return;   // 시험이 부른 틱만(배경 틱은 무시)
            RegionTick t = e.region();
            kept.set(t);
            log.add("start:" + t.world() + ":" + t.owns(0, 0) + ":" + (t.chunkCount() >= 1) + ":" + t.worldTicking() + ":" + t.players().size()
                    + ":" + Thread.currentThread().getName());
        });
        host.eventsImpl().subscribe(plugin, RegionTickEndEvent.class, e -> {
            if (!recording) return;
            assertSame(kept.get(), e.region(), "끝 이벤트는 같은 보기를 준다");
            log.add("end:" + (e.tickNanos() > 0) + ":" + Thread.currentThread().getName());
        });
        assertTrue(core.world().levelServices().gameEvents().wantsRegionTick());
        String thread = onRegion(r -> {
            Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
            p.inventory(new PlayerInventory());
            p.applyMove(8.5, -60, 8.5, 0, 0, true);
            r.adopt(p);
            recording = true;
            r.tick();
            recording = false;
            return Thread.currentThread().getName();
        });
        assertEquals(List.of("start:minecraft:overworld:true:true:true:1:" + thread, "end:true:" + thread), log);
        RegionTick t = kept.get();
        assertEquals("minecraft:overworld", t.world(), "변하지 않는 값은 끝난 뒤에도 읽힌다");
        assertThrows(IllegalStateException.class, t::gameTime, "끝난 틱의 보기는 닫힌다");
        assertThrows(IllegalStateException.class, () -> t.owns(0, 0));
    }

    /** /tick freeze 중에도 region 틱 이벤트는 오고, worldTicking 이 거짓이다. 처리기가 던져도 틱은 끝까지 간다. */
    @Test
    void frozenTickReportsNotTickingAndThrowingHandlerDoesNotBreakTheTick() throws Exception {
        core.tickState().setFrozen(true);
        List<Boolean> ticking = new CopyOnWriteArrayList<>();
        List<Boolean> ended = new CopyOnWriteArrayList<>();
        host.eventsImpl().subscribe(plugin, RegionTickStartEvent.class, e -> {
            if (!recording) return;
            ticking.add(e.region().worldTicking());
            throw new IllegalStateException("plugin bug");
        });
        host.eventsImpl().subscribe(plugin, RegionTickEndEvent.class, e -> { if (recording) ended.add(true); });
        onRegion(r -> {
            recording = true;
            r.tick();
            recording = false;
            return null;
        });
        assertEquals(List.of(false), ticking);
        assertEquals(List.of(true), ended);
    }

    /** 활성 범위가 켜져 있어도 늘 활성으로 표시한 몹은 범위 밖에서 제 틱을 돈다. 표시하지 않은 쌍둥이는 비활성. */
    @Test
    void alwaysTickActiveEntityIgnoresActivationRange() throws Exception {
        EntityActivationSettings.install(EntityActivationSettings.DEFAULT);
        boolean[] out = onRegion(r -> {
            Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
            p.inventory(new PlayerInventory());
            p.applyMove(8.5, -60, 8.5, 0, 0, true);
            r.adopt(p);
            for (int x = 0; x <= 5; x++) {
                ChunkPos cp = new ChunkPos(x, 0);
                r.chunkAtBlocking(cp);
                core.world().subscribeChunk(cp, p);
            }
            Mob plain = zombie(r, 8.5 + 60), pinned = zombie(r, 8.5 + 60);
            var handle = (org.domi.furnace.api.entity.Entity) EntityHandle.of(host, pinned);
            var state = handle.stateNow().orElseThrow();
            state.setAlwaysTickActive(true);
            boolean read = state.alwaysTickActive();
            r.tick();
            return new boolean[] {read, EntityActivation.isMarkedActive(plain), EntityActivation.isMarkedActive(pinned), pinned.pluginAlwaysActive};
        });
        assertTrue(out[0]);
        assertFalse(out[1], "표시 안 한 60칸 좀비는 비활성");
        assertTrue(out[2], "표시한 60칸 좀비는 활성");
        assertTrue(out[3]);
    }

    /** 엔티티별 추적 거리: 줄이면 그 플레이어에게서 지워지고, 0 이면 추적 자체가 없고, -1 이면 종류 기본으로 다시 보인다. 간격은 핸들·상태에 남는다. */
    @Test
    void trackingRangeAndIntervalPerEntity() throws Exception {
        ChunkPos near = new ChunkPos(1, 0);
        Player player = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        onRegion(r -> {
            player.inventory(new PlayerInventory());
            player.applyMove(8.5, -60, 8.5, 0, 0, true);
            r.adopt(player);
            for (ChunkPos cp : new ChunkPos[] {C00, near}) {
                r.chunkAtBlocking(cp);
                core.world().subscribeChunk(cp, player);
            }
            return null;
        });
        for (ChunkPos cp : new ChunkPos[] {C00, near}) core.world().chunkDelivered(cp, player, core.world().subscriptionOf(cp, player));
        int[] out = onRegion(r -> {
            Mob m = zombie(r, 8.5 + 20);
            var state = ((org.domi.furnace.api.entity.Entity) EntityHandle.of(host, m)).stateNow().orElseThrow();
            int[] res = new int[6];
            res[0] = viewers(m);
            state.setTrackingRange(8);
            res[1] = viewers(m);
            state.setTrackingRange(0);
            res[2] = m.tracker == null ? 1 : 0;
            state.setTrackingRange(-1);
            res[3] = viewers(m);
            state.setTrackingInterval(7);
            res[4] = state.trackingInterval();
            res[5] = state.trackingRange();
            return res;
        });
        assertArrayEquals(new int[] {1, 0, 1, 1, 7, -1}, out);
    }

    private static int viewers(Mob m) {
        int[] n = {0};
        if (m.tracker != null) m.tracker.forEachViewer(p -> n[0]++);
        return n[0];
    }

    private static Mob zombie(Region r, double x) {
        Mob m = (Mob) Entities.create(r.level(), "minecraft:zombie");
        m.moveTo(x, -60, 8.5, 0, 0);
        r.level().addFreshEntity(m);
        return m;
    }
}

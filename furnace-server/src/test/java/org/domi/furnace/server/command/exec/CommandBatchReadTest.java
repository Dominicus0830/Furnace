// 여러 소스의 읽기를 한꺼번에 묻는 단계(AsyncRedirectModifier.readsOnly)와 선택자의 구역 조회: 하나씩 묻고 모두 훑던 때와 결과가 같아야 한다.
package org.domi.furnace.server.command.exec;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.arguments.EntityArgument;
import org.domi.furnace.server.command.arguments.EntitySelector;
import org.domi.furnace.server.command.brigadier.ContextChain;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.sched.GlobalThread;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.RegionLevel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandBatchReadTest {

    private static final int SOURCES = 6;
    private static final SimpleCommandExceptionType NOPE = new SimpleCommandExceptionType(Text.text("nope"));

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    /** 물은 순서(소스 번호)와 받은 일. */
    final List<String> log = Collections.synchronizedList(new ArrayList<>());
    final List<Double> ran = Collections.synchronizedList(new ArrayList<>());
    /** 소스 콜백에 온 실패 수. */
    final AtomicInteger failures = new AtomicInteger();
    int failLater = -1, failNow = -1;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        var d = core.commands().getDispatcher();
        d.register(LiteralArgumentBuilder.<CommandSource>literal("many").fork(d.getRoot(), c -> {
            List<CommandSource> out = new ArrayList<>();
            for (int i = 0; i < SOURCES; i++) {
                out.add(c.getSource().withPosition(i, 0, 0).withCallback((ok, v) -> {
                    if (!ok) failures.incrementAndGet();
                    return ResultCallback.DONE;
                }));
            }
            return out;
        }));
        d.register(LiteralArgumentBuilder.<CommandSource>literal("look").forkReading(d.getRoot(), c -> look(c.getSource())));
        d.register(LiteralArgumentBuilder.<CommandSource>literal("change").forkAsync(d.getRoot(), c -> look(c.getSource())));
        d.register(LiteralArgumentBuilder.<CommandSource>literal("probe").executes(c -> {
            ran.add(c.getSource().x());
            return 1;
        }));
    }

    @AfterEach
    void tearDown() { sched.close(); }

    /** 답을 조금 뒤 다른 스레드에서 준다. */
    private CompletableFuture<Collection<CommandSource>> look(CommandSource s) throws org.domi.furnace.server.command.brigadier.CommandSyntaxException {
        int i = (int) s.x();
        log.add("ask " + i);
        if (i == failNow) throw NOPE.create();
        return CompletableFuture.supplyAsync(() -> {
            log.add("answer " + i);
            if (i == failLater) throw new java.util.concurrent.CompletionException(NOPE.create());
            return List.of(s);
        }, CompletableFuture.delayedExecutor(30, TimeUnit.MILLISECONDS));
    }

    private void runLine(String line) {
        var g = (GlobalThread) sched.global();
        var src = CommandSource.console(core);
        var d = core.commands().getDispatcher();
        g.submit(() -> {
            ExecutionContext ctx = new ExecutionContext(1000, 1000, g, r -> g.execute(r), Duration.ofSeconds(10));
            ContextChain<CommandSource> chain = ContextChain.tryFlatten(d.parse(line, src).getContext().build(line)).orElseThrow();
            ExecutionContext.queueInitialCommandExecution(ctx, line, chain, src, ResultCallback.EMPTY);
            ctx.run();
            return ctx.onFinished();
        }).thenCompose(f -> f).orTimeout(20, TimeUnit.SECONDS).join();
    }

    @Test
    void readsAreAskedTogetherAndTakenInOrder() {
        runLine("many look probe");
        assertEquals(List.of(0.0, 1.0, 2.0, 3.0, 4.0, 5.0), ran);
        for (int i = 0; i < SOURCES; i++) assertEquals("ask " + i, log.get(i), "답을 기다리지 않고 모두 묻는다: " + log);
    }

    @Test
    void modifiersThatChangeTheWorldStillGoOneByOne() {
        runLine("many change probe");
        assertEquals(List.of(0.0, 1.0, 2.0, 3.0, 4.0, 5.0), ran);
        for (int i = 0; i < SOURCES; i++) assertEquals(List.of("ask " + i, "answer " + i), log.subList(i * 2, i * 2 + 2));
    }

    @Test
    void aFailedSourceDropsOutAlone() {
        for (boolean later : new boolean[] {true, false}) {   // 답으로 오는 오류, 묻는 자리에서 바로 나는 오류
            failLater = later ? 2 : -1;
            failNow = later ? -1 : 2;
            ran.clear();
            runLine("many look probe");
            assertEquals(List.of(0.0, 1.0, 3.0, 4.0, 5.0), ran);
            assertEquals(0, failures.get(), "수정자의 오류는 소스 콜백을 부르지 않는다(바닐라 handleError)");
        }
    }

    @Test
    void selectorsFindTheSameEntitiesAsAFullScan() throws Exception {
        core.world().submitAtChunk(new ChunkPos(0, 0), r -> {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) r.chunkAtBlocking(new ChunkPos(x, z));
            Random rnd = new Random(5);
            String[] types = {"minecraft:pig", "minecraft:armor_stand", "minecraft:marker", "minecraft:ghast", "minecraft:item_frame"};
            for (int i = 0; i < 400; i++) {
                Entity e = Entities.create(r.level(), types[i % types.length]);
                double step = i % 3 == 0 ? 1.0 : 0.37;   // 경계에 딱 걸리는 좌표도 섞는다
                e.moveTo(Math.floor(rnd.nextInt(96) - 48) * step, -60 + rnd.nextInt(60) * step, Math.floor(rnd.nextInt(96) - 48) * step, 0, 0);
                r.level().addFreshEntity(e);
            }
            return null;
        }).get(30, TimeUnit.SECONDS);
        String[] ranges = {"0", "..0.5", "..3", "2..9", "..16", "..40", "10..", "..100000"};
        double[][] at = {{0, -60, 0}, {-16, -56, 16}, {7.4, -50, -20.35}, {48, -30, 48}};
        int hits = 0;
        for (double[] p : at) {
            for (String range : ranges) hits += same("@e[distance=" + range + "]", p);
            for (String box : new String[] {"dx=0", "dx=3,dy=3,dz=3", "dx=-20,dy=8,dz=-20", "dx=60,dy=60,dz=60", "dx=5,dy=5,dz=5,distance=..4"}) hits += same("@e[" + box + "]", p);
        }
        assertTrue(hits > 500, "고른 엔티티가 너무 적다: " + hits);
    }

    /** 선택자 결과가 모든 엔티티에 조건을 직접 견준 것과 같은가(순서 포함: id 순). 고른 수를 돌려준다. */
    private int same(String text, double[] p) throws Exception {
        CommandSource src = CommandSource.console(core).withPosition(p[0], p[1], p[2]);
        EntitySelector sel = EntityArgument.entities().parse(new StringReader(text));
        List<Rider> got = ((GlobalThread) sched.global()).submit(() -> {
            try {
                return sel.findRiders(src);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).thenCompose(f -> f).get(10, TimeUnit.SECONDS);
        List<Integer> want = core.world().submitAtChunk(new ChunkPos(0, 0), r -> brute(r.level(), text, p)).get(10, TimeUnit.SECONDS);
        assertEquals(want, got.stream().map(e -> ((Entity) e).id()).toList(), text + " at " + java.util.Arrays.toString(p));
        return got.size();
    }

    private static List<Integer> brute(RegionLevel level, String text, double[] p) {
        double[] d = new double[3];
        boolean box = false;
        double min = 0, max = Double.MAX_VALUE;
        for (String opt : text.substring(3, text.length() - 1).split(",")) {
            String key = opt.substring(0, opt.indexOf('=')), v = opt.substring(opt.indexOf('=') + 1);
            if (key.equals("distance")) {
                int dots = v.indexOf("..");
                if (dots < 0) min = max = Double.parseDouble(v);
                else {
                    if (dots > 0) min = Double.parseDouble(v.substring(0, dots));
                    if (dots + 2 < v.length()) max = Double.parseDouble(v.substring(dots + 2));
                }
            } else {
                box = true;
                d[key.charAt(1) - 'x'] = Double.parseDouble(v);
            }
        }
        List<Integer> out = new ArrayList<>();
        for (Entity e : level.entities().all()) {
            double dx = e.x() - p[0], dy = e.y() - p[1], dz = e.z() - p[2], sq = dx * dx + dy * dy + dz * dz;
            if (sq < min * min || sq > max * max) continue;
            if (box && !e.boundingBox().intersects(Math.min(p[0], p[0] + d[0]), Math.min(p[1], p[1] + d[1]), Math.min(p[2], p[2] + d[2]),
                    Math.max(p[0], p[0] + d[0]) + 1, Math.max(p[1], p[1] + d[1]) + 1, Math.max(p[2], p[2] + d[2]) + 1)) continue;
            out.add(e.id());
        }
        Collections.sort(out);
        return out;
    }

    @Test
    void bothWaysOfScanningABoxAgree() throws Exception {
        core.world().submitAtChunk(new ChunkPos(0, 0), r -> {
            r.chunkAtBlocking(new ChunkPos(0, 0));
            r.chunkAtBlocking(new ChunkPos(-1, 0));
            Random rnd = new Random(9);
            for (int i = 0; i < 60; i++) {
                Entity e = Entities.create(r.level(), i % 5 == 0 ? "minecraft:ghast" : "minecraft:pig");
                e.moveTo(rnd.nextDouble() * 31 - 15.5, -60 + rnd.nextDouble() * 50, rnd.nextDouble() * 15, 0, 0);
                r.level().addFreshEntity(e);
            }
            var store = r.level().entities();
            for (int i = 0; i < 300; i++) {
                double x = rnd.nextDouble() * 40 - 20, y = -62 + rnd.nextDouble() * 55, z = rnd.nextDouble() * 20 - 3, s = i % 2 == 0 ? rnd.nextDouble() * 6 : rnd.nextDouble() * 90;
                AABB box = new AABB(x, y, z, x + s, y + s, z + s);
                Set<Integer> a = new HashSet<>(), b = new HashSet<>();
                store.forEachIn(box, e -> assertTrue(a.add(e.id())));
                store.forEachInAnySize(box, e -> assertTrue(b.add(e.id())));
                assertEquals(a, b, box.toString());
            }
            return null;
        }).get(30, TimeUnit.SECONDS);
    }
}

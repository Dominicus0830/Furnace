// 함수 하나가 도는 동안 그 함수가 만진 region 의 틱이 끼지 않는다(CommandHold) — 바닐라는 함수가 끝날 때까지 월드가 선다.
// region 이 바쁠 때, 두 region 을 오갈 때, 명령 블록이 불렀을 때(서로 상대 region 을 만지는 두 명령 블록 포함), 청크 생성을 기다리는 명령이 섞였을 때를 본다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.CommandBlockEntity;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.server.command.exec.CommandResult;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandHoldTest {

    private static final ChunkPos NEAR = new ChunkPos(0, 0), FAR = new ChunkPos(200, 200);   // 3200칸 — 다른 region
    private static final Prop FACING = B.prop("facing");

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private DataPackManager packs;
    private Path functions;
    private final AtomicBoolean busy = new AtomicBoolean(true);
    /** 함수 안의 rt 명령이 적은 그 region 의 틱 수. */
    private final Map<String, Long> ticks = new ConcurrentHashMap<>();

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(tmp.resolve("server.properties"), "enable-command-block=true\n");
        CommandDrainGate.newGlobalTick();
        sched = new FurnaceSchedulerImpl(50_000_000L, 3);
        core = TestServers.core(tmp, sched);
        core.world().setRegistries(BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        for (ChunkPos cp : List.of(NEAR, FAR)) core.world().submitAtChunk(cp, r -> r.chunkAtBlocking(cp)).get(30, TimeUnit.SECONDS);
        assertNotSame(region(NEAR), region(FAR), "두 region");
        for (String at : List.of("near", "far")) {
            ChunkPos cp = at.equals("near") ? NEAR : FAR;
            for (String when : List.of("start", "end")) {
                core.commands().getDispatcher().register(LiteralArgumentBuilder.<CommandSource>literal("rt-" + at + "-" + when).executes(c -> EntityOps.result(c.getSource(),
                        EntityOps.atRegion(core.world(), cp.x() * 16, cp.z() * 16, r -> {
                            ticks.put(at + when, r.tickCount());
                            return 1;
                        }))));
            }
        }
        Path vanilla = tmp.resolve("vanilla");
        Files.createDirectories(vanilla.resolve("data/minecraft/tags/items"));
        Files.writeString(vanilla.resolve("data/minecraft/tags/items/x.json"), "{\"values\":[]}");
        Path pack = tmp.resolve("datapacks/mine");
        functions = pack.resolve("data/t/functions");
        Files.createDirectories(functions);
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":15}}");
        fn("short", 4, true);
        fn("long", 4000, true);
        fn("near", 3000, false);
        fn("far", 3000, false);
        Files.writeString(functions.resolve("wait.mcfunction"), String.join("\n", "setblock 1 -60 9 stone", "summon cow 3 -59 3",
                "spreadplayers 6000 6000 0 40 false @e[type=cow,limit=1]", "setblock 2 -60 9 stone", "execute if entity @e[type=cow,x=5900,y=-64,z=5900,dx=200,dy=384,dz=200] run setblock 3 -60 9 stone") + "\n");
        packs = DataPackManager.start(vanilla, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY,
                List.of("vanilla"), List.of()), RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        core.dataPacks(packs);
        core.loadFunctions();
        sched.global().execute(() -> { }).get(10, TimeUnit.SECONDS);   // replaceLibrary 홉이 끝나기를 기다린다
    }

    @AfterEach
    void tearDown() throws Exception {
        busy.set(false);
        core.plugins().close();
        sched.close();
        if (packs != null) packs.close();
        TestServers.drainIoPools();
    }

    /** 두 region 을 번갈아 만지는 n 줄. probe 면 앞뒤로 두 region 의 틱 수를 적는다. */
    private void fn(String name, int n, boolean probe) throws Exception {
        List<String> l = new ArrayList<>();
        if (probe) l.addAll(List.of("rt-near-start", "rt-far-start"));
        for (int i = 0; i < n; i++) {
            int o = i % 2 == 0 ? 0 : 3200;
            l.add("setblock " + (o + i / 2 % 16) + " " + (-50 + i / 512) + " " + (o + i / 32 % 16) + " " + (name.equals("far") ? "gold_block" : "stone") + " replace");
        }
        if (probe) l.addAll(List.of("rt-near-end", "rt-far-end"));
        Files.writeString(functions.resolve(name + ".mcfunction"), String.join("\n", l) + "\n");
    }

    private Region region(ChunkPos cp) throws Exception { return core.world().submitAtChunk(cp, r -> r).get(10, TimeUnit.SECONDS); }

    private CommandResult run(String command) {
        return core.commands().performPrefixedCommandAsync(CommandSource.console(core), command).orTimeout(30, TimeUnit.SECONDS).join();
    }

    /** 그 region 의 틱마다 millis 만큼 일을 시킨다(바쁜 region). */
    private void load(ChunkPos cp, int millis) {
        core.world().runAtChunk(cp, new java.util.function.Consumer<>() {
            @Override
            public void accept(Region r) {
                long end = System.nanoTime() + millis * 1_000_000L;
                while (System.nanoTime() < end) Thread.onSpinWait();
                if (busy.get()) r.schedule(Regionizer.chunkKey(cp.x(), cp.z()), this, 1);
            }
        });
    }

    @Test
    void noRegionTickFallsInsideAFunction() throws Exception {
        load(NEAR, 12);
        load(FAR, 20);
        long before = region(NEAR).tickCount();
        for (int i = 0; i < 60; i++) {
            ticks.clear();
            run("function t:" + (i % 6 == 0 ? "long" : "short"));
            assertEquals(ticks.get("nearstart"), ticks.get("nearend"), "함수 도중에 region 틱이 끼었다: " + i);
            assertEquals(ticks.get("farstart"), ticks.get("farend"), "함수 도중에 먼 region 틱이 끼었다: " + i);
            Thread.sleep(i % 7);
        }
        assertTrue(region(NEAR).tickCount() > before + 5, "함수 사이에는 region 이 돈다");
        assertFalse(sched.global().submit(RegionBorrow::active).get(10, TimeUnit.SECONDS), "쥔 region 을 다 돌려주었다");
    }

    /** 밀린 명령은 바쁜 region 의 틱을 하나씩 기다리지 않는다 — 바닐라는 밀린 콘솔 줄을 한 틱 안에서 이어 돌린다. */
    @Test
    void queuedCommandsDoNotWaitForOneBusyTickEach() throws Exception {
        load(NEAR, 40);
        run("setblock 0 -60 0 stone");
        long before = region(NEAR).tickCount();
        List<CompletableFuture<CommandResult>> all = new ArrayList<>();
        List<Integer> order = java.util.Collections.synchronizedList(new ArrayList<>());
        long start = System.nanoTime();
        for (int i = 0; i < 300; i++) {
            int n = i;
            var f = core.commands().performPrefixedCommandAsync(CommandSource.console(core), "setblock " + i % 16 + " " + (-50 + i / 256) + " " + i / 16 % 16 + " " + (i % 2 == 0 ? "stone" : "gold_block"));
            all.add(f);
            f.whenComplete((r, ex) -> order.add(n));
        }
        for (var f : all) assertTrue(f.get(30, TimeUnit.SECONDS).success());
        long took = System.nanoTime() - start;
        for (int i = 0; i < 300; i++) assertEquals(i, order.get(i), "들어온 순서대로");
        assertTrue(region(NEAR).tickCount() - before < 60, "명령마다 틱 하나씩 기다렸다: " + (region(NEAR).tickCount() - before) + "틱, " + took / 1_000_000L + "ms");
        assertFalse(sched.global().submit(RegionBorrow::active).get(10, TimeUnit.SECONDS), "쥔 region 을 다 돌려주었다");
    }

    /** 묶음 가운데 청크를 기다리는 명령이 끼어도 순서가 그대로이고, 기다리는 동안 region 을 쥐지 않는다. */
    @Test
    void commandWaitingInsideABatchKeepsOrder() throws Exception {
        load(NEAR, 10);
        run("summon cow 3 -59 3");
        List<CompletableFuture<CommandResult>> all = new ArrayList<>();
        sched.global().execute(() -> { });
        for (String c : List.of("setblock 1 -60 9 stone", "spreadplayers 9000 9000 0 40 false @e[type=cow,limit=1]", "execute if block 1 -60 9 stone run setblock 2 -60 9 stone",
                "execute if entity @e[type=cow,x=8900,y=-64,z=8900,dx=200,dy=384,dz=200] run setblock 3 -60 9 stone")) {
            all.add(core.commands().performPrefixedCommandAsync(CommandSource.console(core), c));
        }
        for (var f : all) assertTrue(f.get(30, TimeUnit.SECONDS).success());
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 2 -60 9 stone if block 3 -60 9 stone"));
        assertFalse(sched.global().submit(RegionBorrow::active).get(10, TimeUnit.SECONDS), "쥔 region 을 다 돌려주었다");
    }

    /** 묶음 안의 하나가 던져도 나머지는 돌고, 그 하나의 결과만 실패한다. */
    @Test
    void failureInABatchStaysWithItsOwnCommand() throws Exception {
        var gate = new java.util.concurrent.CountDownLatch(1);
        sched.global().execute(() -> {
            try { gate.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        });
        List<String> ran = java.util.Collections.synchronizedList(new ArrayList<>());
        var inbox = core.commands().inbox();
        var a = inbox.execute(() -> ran.add("a"));
        var b = inbox.execute(() -> { throw new IllegalStateException("시험"); });
        var c = inbox.execute(() -> ran.add("c"));
        gate.countDown();
        a.get(10, TimeUnit.SECONDS);
        c.get(10, TimeUnit.SECONDS);
        assertThrows(java.util.concurrent.ExecutionException.class, () -> b.get(10, TimeUnit.SECONDS));
        inbox.execute(() -> ran.add("d")).get(10, TimeUnit.SECONDS);
        assertEquals(List.of("a", "c", "d"), ran);
    }

    /** 명령 블록 하나를 놓고 그 틱을 직접 부른다. 돌아온 때 함수가 끝까지 돌았는지(마지막 칸)를 준다. */
    private CompletableFuture<Boolean> commandBlock(ChunkPos cp, String command, Pos last, String block) {
        return core.world().submitAtChunk(cp, r -> {
            var level = r.level();
            Pos p = new Pos(cp.x() * 16 + 1, -60, cp.z() * 16 + 1);
            level.setBlock(p, FACING.with(B.defaultState("minecraft:command_block"), "east"), 3);
            var be = (CommandBlockEntity) level.getBlockEntity(p);
            be.logic().setCommand(command);
            be.markConditionMet(level);
            int s = level.getBlockState(p);
            BlockBehaviors.of(s).tick(s, level, p, level.random());
            return !be.logic().isRunning() && B.is(level.getBlockState(last), "minecraft:" + block);
        });
    }

    private static final Pos LAST_NEAR = new Pos(11, -45, 13), LAST_FAR = new Pos(3211, -45, 3213);   // i = 2998, 2999

    @Test
    void functionFromACommandBlockFinishesInsideThatTick() throws Exception {
        run("function t:near");   // 데우기
        run("fill 0 -50 0 15 -44 15 air");
        long timeouts = RegionBorrow.stats()[2];
        assertTrue(commandBlock(NEAR, "function t:near", LAST_NEAR, "stone").get(30, TimeUnit.SECONDS), "20ms 예산보다 긴 함수도 명령 블록의 틱 안에서 끝난다");
        assertEquals(timeouts, RegionBorrow.stats()[2], "빌리지 못한 region 이 없다");
    }

    @Test
    void commandBlocksTouchingEachOthersRegionNeverStall() throws Exception {
        run("function t:near");
        run("function t:far");
        long timeouts = RegionBorrow.stats()[2], start = System.nanoTime();
        for (int i = 0; i < 15; i++) {
            var a = commandBlock(NEAR, "function t:near", LAST_NEAR, "stone");
            var b = commandBlock(FAR, "function t:far", LAST_FAR, "gold_block");
            a.get(20, TimeUnit.SECONDS);   // 둘째로 선 쪽은 앞 함수를 기다리다 예산을 넘길 수 있다 — 멈추지 않고 돌아오기만 하면 된다
            b.get(20, TimeUnit.SECONDS);
        }
        run("say done");
        assertEquals(timeouts, RegionBorrow.stats()[2], "빌리지 못한 region 이 없다");
        assertTrue(System.nanoTime() - start < 20_000_000_000L, "서로 기다리며 서지 않는다");
    }

    @Test
    void commandWaitingForChunksDoesNotKeepRegionsStopped() throws Exception {
        load(NEAR, 1);
        long before = region(NEAR).tickCount();
        run("function t:wait");   // spreadplayers 가 안 올라온 청크를 만들며 기다린다
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 1 -60 9 stone if block 2 -60 9 stone"));
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 3 -60 9 stone"), "옮긴 뒤의 줄이 옮긴 자리를 본다");
        assertTrue(region(NEAR).tickCount() >= before);
        assertFalse(sched.global().submit(RegionBorrow::active).get(10, TimeUnit.SECONDS), "쥔 region 을 다 돌려주었다");
    }
}

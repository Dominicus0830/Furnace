// O11 P-O11-01: 명령 큐도 region 급한 작업을 곧바로 돌린다(commands.region-drain). 리전 접근 한 줄이 한 틱씩 걸려 #tick 함수가 초당 6.7 번만 돌던 문제와,
// 켜고 꺼도 함수 결과(줄 순서·점수·블록·엔티티)가 바닐라 기대값과 같은지, 예산을 넘기면 예전처럼 다음 틱으로 물러나는지 본다.
package org.domi.furnace.server.command.exec;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.config.OperatorOptions;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.CommandDrainGate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandRegionDrainTest {

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    DataPackManager packs;
    Path functionDir;
    Path vanilla;

    static final ChunkPos FAR = new ChunkPos(200, 200);   // 3200 블록 — 0,0 과 다른 region

    @BeforeEach
    void setUp() throws Exception {
        CommandDrainGate.newGlobalTick();
        sched = new FurnaceSchedulerImpl(50_000_000L, 4);
        core = TestServers.core(tmp, sched);
        core.world().awaitChunk(new ChunkPos(0, 0));
        core.world().awaitChunk(FAR);
        DeferredResultTest.spawnCows(core, 2);
        vanilla = tmp.resolve("vanilla");
        Files.createDirectories(vanilla.resolve("data/minecraft/tags/item"));
        Files.writeString(vanilla.resolve("data/minecraft/tags/item/x.json"), "{\"values\":[]}");
        Path pack = tmp.resolve("datapacks/mine");
        Files.createDirectories(pack);
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":48}}");
        functionDir = pack.resolve("data/t/function");
        Files.createDirectories(functionDir);
        run("scoreboard objectives add o dummy");
    }

    @AfterEach
    void tearDown() {
        OperatorOptions.install(null);
        sched.close();
        if (packs != null) packs.close();
    }

    private void fn(String name, String... lines) throws IOException {
        Files.writeString(functionDir.resolve(name + ".mcfunction"), String.join("\n", lines) + "\n");
    }

    private void tickTag(String... values) throws IOException {
        Path dir = tmp.resolve("datapacks/mine/data/minecraft/tags/function");
        Files.createDirectories(dir);
        StringBuilder sb = new StringBuilder("{\"values\":[");
        for (int i = 0; i < values.length; i++) sb.append(i > 0 ? "," : "").append('"').append(values[i]).append('"');
        Files.writeString(dir.resolve("tick.json"), sb.append("]}").toString());
    }

    private void load() throws Exception {
        if (packs != null) packs.close();
        packs = DataPackManager.start(vanilla, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true, false,
                org.domi.furnace.server.world.GameMode.SURVIVAL, false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        core.dataPacks(packs);
        core.loadFunctions();
        sched.global().execute(() -> { }).get(10, TimeUnit.SECONDS);   // replaceLibrary 홉이 끝나기를 기다린다
    }

    private static void drain(boolean on) {
        var d = OperatorOptions.DEFAULT;
        OperatorOptions.install(new OperatorOptions(d.strictChatOrder(), d.unsignedChatAsSystem(), d.serverBrand(), d.announceSleepStatus(),
                d.confirmInterrupt(), d.interruptConfirmSeconds(), d.motdFormat(), d.gravityBlockPortalDupe(), d.sendNamespacedCommands(), on));
    }

    private CommandResult run(String command) {
        return core.commands().performPrefixedCommandAsync(CommandSource.console(core), command).orTimeout(20, TimeUnit.SECONDS).join();
    }

    private Integer score(String holder) {
        CommandResult r = run("scoreboard players get " + holder + " o");
        return r.success() ? r.result() : null;
    }

    // ---------------------------------------------------------------- #tick 함수 실행률

    /** 50ms 간격으로 전역 틱을 secs 초 돌리고, 지난 틱 수를 돌려준다. */
    private int driveTicks(double secs) throws Exception {
        ScheduledExecutorService timer = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        int[] ticks = {0};
        timer.scheduleAtFixedRate(() -> sched.global().execute(() -> { ticks[0]++; core.tick(); }), 0, 50, TimeUnit.MILLISECONDS);
        Thread.sleep((long) (secs * 1000));
        timer.shutdownNow();
        timer.awaitTermination(2, TimeUnit.SECONDS);
        sched.global().execute(() -> { }).get(10, TimeUnit.SECONDS);
        return ticks[0];
    }

    private double tickFunctionRatio(String... hopLines) throws Exception {
        fn("tick", prepend("scoreboard players add #runs o 1", hopLines));
        tickTag("t:tick");
        load();
        int ticks = driveTicks(3.0);
        // 마지막 실행(아직 도는 중)이 끝나기를 기다린 뒤 센다
        Thread.sleep(300);
        int runs = score("#runs");
        System.out.printf("TICKFN hops=%d drain=%s: %d runs / %d ticks%n", hopLines.length, OperatorOptions.current().commandRegionDrain(), runs, ticks);
        assertTrue(runs <= ticks + 1, "바닐라처럼 한 틱에 한 번보다 많이 돌 수 없다: " + runs + " / " + ticks);
        return (double) runs / ticks;
    }

    private static String[] prepend(String first, String[] rest) {
        List<String> all = new ArrayList<>();
        all.add(first);
        all.addAll(List.of(rest));
        return all.toArray(String[]::new);
    }

    private static final String HOP = "execute if block 0 -61 0 minecraft:stone";

    @Test
    void tickFunctionWithThreeRegionAccessesRunsEveryTick() throws Exception {
        double ratio = tickFunctionRatio(HOP, HOP, HOP);
        assertTrue(ratio >= 0.8, "리전 접근 3번이어도 #tick 함수가 매 틱 돌아야 한다(바닐라 20/s): " + ratio);
    }

    @Test
    void tickFunctionWithSetblockAndReadRunsEveryTick() throws Exception {
        double ratio = tickFunctionRatio("setblock 0 -61 0 minecraft:stone", HOP, "setblock 0 -61 0 minecraft:air", HOP);
        assertTrue(ratio >= 0.8, "쓰기·읽기 섞인 #tick 함수도 매 틱 돌아야 한다: " + ratio);
    }

    @Test
    void optionOffKeepsTheOldOneTickPerRegionAccessBehaviour() throws Exception {
        drain(false);
        double ratio = tickFunctionRatio(HOP, HOP, HOP);
        assertTrue(ratio < 0.75, "commands.region-drain=false 면 예전처럼 접근 한 줄이 한 틱씩 걸린다(약 1/3): " + ratio);
    }

    // ---------------------------------------------------------------- 짧은 작업을 그 자리에서(Regionizer.runIdleNow)

    @Test
    void shortCommandWorkRunsOnTheGlobalThreadWhenTheRegionIsIdle() throws Exception {
        boolean here = false;
        for (int i = 0; i < 200 && !here; i++) {   // region 이 틱 중이면 예전처럼 보낸다 — 쉬는 때를 만날 때까지
            var ran = new java.util.concurrent.CompletableFuture<Boolean>();
            sched.global().execute(() -> {
                Thread global = Thread.currentThread();
                CommandDrainGate.newGlobalTick();
                CommandDrainGate.inCommandScope(() -> core.world().runAtNowIfIdle(0, 0, r -> ran.complete(Thread.currentThread() == global && r.isOwnerThread())));
            });
            here = ran.get(10, TimeUnit.SECONDS);
        }
        assertTrue(here, "쉬는 region 의 짧은 작업은 전역 스레드가 region 을 쥐고 바로 돈다");
        assertNull(core.world().regionizer().ownedByCurrentThread());
        assertEquals(1, run("setblock 0 70 0 minecraft:gold_block").result(), "돌려준 뒤에도 region 이 보통으로 돈다");
    }

    /** 예산을 다 써도 다음 전역 틱까지 시간이 남았으면 쉬는 region 의 짧은 작업은 이어서 돌고, 마감이 지났으면(밀린 서버) 예전처럼 물러난다. */
    @Test
    void shortCommandWorkUsesTheTimeLeftBeforeTheNextGlobalTick() throws Exception {
        drain(true);
        try {
            assertTrue(ranHereWithoutBudget(1_000_000_000L, 200), "남는 시간에 이어서 돈다");
            assertFalse(ranHereWithoutBudget(-1L, 20), "마감이 지났으면 region 에 보낸다");
        } finally {
            CommandDrainGate.tickDeadline(() -> 0L);
            CommandDrainGate.newGlobalTick();
        }
    }

    private boolean ranHereWithoutBudget(long untilDeadline, int tries) throws Exception {
        CommandDrainGate.tickDeadline(() -> System.nanoTime() + untilDeadline);
        for (int i = 0; i < tries; i++) {
            var ran = new java.util.concurrent.CompletableFuture<Boolean>();
            sched.global().execute(() -> {
                Thread global = Thread.currentThread();
                CommandDrainGate.newGlobalTick();
                CommandDrainGate.charge(CommandDrainGate.budgetNanos());
                CommandDrainGate.inCommandScope(() -> core.world().runAtNowIfIdle(0, 0, r -> ran.complete(Thread.currentThread() == global && r.isOwnerThread())));
            });
            if (ran.get(10, TimeUnit.SECONDS)) return true;
        }
        return false;
    }

    @Test
    void shortCommandWorkNeverOvertakesWorkSentEarlier() throws Exception {
        for (int i = 0; i < 200; i++) {
            List<Integer> order = java.util.Collections.synchronizedList(new ArrayList<>());
            var done = new java.util.concurrent.CompletableFuture<Void>();
            sched.global().execute(() -> {
                CommandDrainGate.newGlobalTick();
                CommandDrainGate.inCommandScope(() -> {
                    core.world().runAt(0, 0, r -> order.add(1));
                    core.world().runAtNowIfIdle(0, 0, r -> {
                        order.add(2);
                        done.complete(null);
                    });
                });
            });
            done.get(10, TimeUnit.SECONDS);
            assertEquals(List.of(1, 2), order);
        }
    }

    @Test
    void longSetblockFunctionLeavesTheSameBlocks() throws Exception {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 3000; i++) lines.add("setblock " + (i & 15) + " " + (70 + (i >> 8)) + " " + (i >> 4 & 15) + " minecraft:" + (i % 3 == 0 ? "stone" : "dirt"));
        lines.add("execute store result score #last o if block 7 81 11 minecraft:dirt");
        fn("many", lines.toArray(String[]::new));
        load();
        run("function t:many");   // return 이 없는 함수라 결과값은 없다
        assertEquals(1, score("#last"), "마지막 줄은 앞의 setblock 이 모두 끝난 뒤 돈다");
        for (int i = 0; i < 3000; i += 97) {
            assertTrue(run("execute if block " + (i & 15) + " " + (70 + (i >> 8)) + " " + (i >> 4 & 15) + " minecraft:" + (i % 3 == 0 ? "stone" : "dirt")).success());
        }
    }

    // ---------------------------------------------------------------- 결과 동일성

    private static final String[] ORDER_SENSITIVE = {
            "setblock 0 70 0 minecraft:stone",
            "execute store result score #a o if block 0 70 0 minecraft:stone",
            "setblock 0 70 0 minecraft:air",
            "execute store result score #b o if block 0 70 0 minecraft:stone",
            "execute store result score #c o if entity @e[type=cow]",
            "tag @e[type=cow] add a",
            "execute as @e[tag=a] run scoreboard players add #n o 1",
            "execute as @e[type=cow] at @s run scoreboard players add #m o 2",
            "tag @e[type=cow] remove a",
            "execute store result score #d o if entity @e[tag=a]",
            "execute if block 0 70 0 minecraft:air run scoreboard players set #e o 9",
    };

    private void assertOrderSensitiveResult() {
        assertEquals(1, score("#a"), "setblock 뒤 if block 은 새 블록을 본다");
        assertEquals(0, score("#b"), "다시 공기로 바꾼 뒤 if block stone 은 실패");
        assertEquals(2, score("#c"), "if entity 의 결과값은 일치한 수");
        assertEquals(2, score("#n"), "tag 가 끝난 뒤 as @e[tag=a] 는 소 두 마리를 돈다");
        assertEquals(4, score("#m"));
        assertEquals(0, score("#d"), "tag remove 가 끝난 뒤 보면 없다");
        assertEquals(9, score("#e"));
    }

    @Test
    void functionResultIsTheSameWithTheGateOpenAndClosed() throws Exception {
        fn("order", ORDER_SENSITIVE);
        load();
        for (boolean on : new boolean[]{true, false}) {
            drain(on);
            for (String h : new String[]{"#a", "#b", "#c", "#n", "#m", "#d", "#e"}) run("scoreboard players reset " + h + " o");
            run("function t:order");
            assertOrderSensitiveResult();
        }
    }

    @Test
    void nestedFunctionsAndReturnKeepTheirOrderWithTheGateOpen() throws Exception {
        fn("inner", "execute store result score #i o if block 0 70 0 minecraft:stone", "return 7", "scoreboard players set #never o 1");
        fn("outer", "setblock 0 70 0 minecraft:stone", "execute store result score #r o run function t:inner", "setblock 0 70 0 minecraft:air",
                "scoreboard players add #s o 1");
        load();
        drain(true);
        run("function t:outer");
        assertEquals(1, score("#i"), "안쪽 함수가 바깥의 setblock 결과를 본다");
        assertEquals(7, score("#r"), "return 값이 store 로 간다");
        assertEquals(1, score("#s"));
        assertNull(score("#never"), "return 뒤 줄은 돌지 않는다");
    }

    // ---------------------------------------------------------------- 시간·예산

    private long timedFunctionMillis(String... lines) throws Exception {
        fn("many", lines);
        load();
        long t0 = System.nanoTime();
        run("function t:many");
        return (System.nanoTime() - t0) / 1_000_000L;
    }

    @Test
    void hundredRegionAccessesFinishWellInsideOneSecondWithTheGateOpen() throws Exception {
        String[] lines = new String[40];
        java.util.Arrays.fill(lines, HOP);
        long ms = timedFunctionMillis(lines);
        System.out.println("DRAIN 40 hops took " + ms + " ms");
        assertTrue(ms < 1000, "40줄이 줄당 1틱(2000ms)이 아니라 몇 틱 안에 끝나야 한다: " + ms + " ms");
    }

    @Test
    void exhaustedBudgetFallsBackToNextTickButStillGivesTheSameResult() throws Exception {
        fn("order", ORDER_SENSITIVE);
        load();
        drain(true);
        // 시험은 전역 틱을 돌리지 않으므로 이번 틱 예산이 되살아나지 않는다 — 다 쓴 상태로 함수를 돌린다
        CommandDrainGate.charge(Long.MAX_VALUE / 4);
        try {
            run("function t:order");
            assertOrderSensitiveResult();   // 느려질 뿐 결과는 같다
        } finally {
            CommandDrainGate.newGlobalTick();
        }
    }

    // ---------------------------------------------------------------- 검토 R2·R3·R4·R7 (PR #271 독립 검토)

    @Test
    void tickFunctionWithTwoHopCommandsRunsEveryTick() throws Exception {
        // data get entity: 선택자 region 에서 끝난 뒤 이어서 소유 region 에 다시 보낸다(두 번째 홉은 region 스레드에서 넣는다) — 명령 범위를 이어받아야 한다
        double ratio = tickFunctionRatio("data get entity @e[type=cow,limit=1] Health", "data get entity @e[type=cow,limit=1] Health");
        assertTrue(ratio >= 0.8, "두 홉 명령 두 줄도 매 틱 돌아야 한다: " + ratio);
    }

    @Test
    void tickFunctionTouchingTwoRegionsRunsEveryTick() throws Exception {
        double ratio = tickFunctionRatio("setblock 3200 -61 3200 minecraft:stone", "execute if block 3200 -61 3200 minecraft:stone", HOP,
                "setblock 3200 -61 3200 minecraft:air", "execute if block 3200 -61 3200 minecraft:stone", HOP);
        assertTrue(ratio >= 0.8, "region 둘을 오가는 #tick 함수도 매 틱 돌아야 한다: " + ratio);
    }

    @Test
    void secondHopCommandStaysOnOneTickWhenTheFunctionFinishesInstantly() throws Exception {
        String[] lines = new String[20];
        java.util.Arrays.fill(lines, "data get entity @e[type=cow,limit=1] Health");
        long ms = timedFunctionMillis(lines);
        System.out.println("DRAIN 20 two-hop took " + ms + " ms");
        assertTrue(ms < 600, "두 홉 명령 20줄이 줄당 1틱(1000ms 이상)이 아니어야 한다: " + ms + " ms");
    }

    @Test
    void sameItemAgeIsReadTwiceInOneTickFunctionRun() throws Exception {
        // 바닐라 불변식: 한 함수 실행 안에서 region 틱이 끼어들지 않는다 — 두 줄이 읽은 Age 가 같다
        run("summon item 0 -60 0 {Item:{id:\"minecraft:stone\",count:1},PickupDelay:32767,Age:0}");
        double ratio = tickFunctionRatio(
                "execute store result score #a o run data get entity @e[type=item,limit=1] Age",
                "execute store result score #b o run data get entity @e[type=item,limit=1] Age",
                "execute unless score #a o = #b o run scoreboard players add #diff o 1");
        assertTrue(ratio >= 0.8, "ratio " + ratio);
        Integer diff = score("#diff");
        assertTrue(diff == null || diff == 0, "한 실행 안에서 Age 가 달라졌다(region 틱이 끼어들었다): " + diff);
    }

    @Test
    void nonCommandGlobalTasksKeepTheirOrderAndAreNotDrained() throws Exception {
        // 명령 범위 밖의 전역 작업(플러그인 전역 스케줄러·전역 틱 몸통 자리)은 문 대상이 아니다 — 같은 region 에 먼저 넣은 비급한 작업을 앞지르지 않는다
        int reorders = 0;
        for (int i = 0; i < 20; i++) {
            CommandDrainGate.newGlobalTick();
            List<String> order = java.util.Collections.synchronizedList(new ArrayList<>());
            java.util.concurrent.CountDownLatch both = new java.util.concurrent.CountDownLatch(2);
            core.world().runAtChunk(FAR, r -> { order.add("first"); both.countDown(); });
            sched.global().execute(() -> core.world().runAtChunk(FAR, r -> { order.add("second"); both.countDown(); }));
            assertTrue(both.await(5, TimeUnit.SECONDS));
            if (order.get(0).equals("second")) reorders++;
            Thread.sleep(7 + (i % 5) * 9);
        }
        assertEquals(0, reorders, "명령과 무관한 전역 작업이 비급한 작업을 앞질렀다");
    }

    @Test
    void oneDrainPassStopsAtTheRemainingGateBudget() throws Exception {
        // 남은 문 예산이 10ms 일 때 1ms 짜리 명령 작업 100개: drain 차례가 예산에서 멈추고 나머지는 다음 틱 머리에서 돈다
        long budget = CommandDrainGate.budgetNanos();
        CommandDrainGate.charge(budget - 10_000_000L);
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(100);
        sched.global().execute(() -> CommandDrainGate.inCommandScope(() -> {
            for (int i = 0; i < 100; i++) core.world().runAtChunk(FAR, r -> { busy(1_000_000L); done.countDown(); });
        }));
        assertTrue(done.await(10, TimeUnit.SECONDS), "나머지는 region 틱 머리에서 마저 돈다");
        long over = CommandDrainGate.usedNanos() - budget;
        System.out.println("BURST used over budget by " + over / 1000 + " us");
        assertTrue(over < 8_000_000L, "drain 차례 하나가 남은 예산을 한참 넘겼다: +" + over / 1_000_000L + " ms");
    }

    private static void busy(long nanos) {
        long end = System.nanoTime() + nanos;
        while (System.nanoTime() < end) Thread.onSpinWait();
    }
}

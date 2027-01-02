// 바닐라 GameTestRunner·GameTestTicker·StructureGridSpawner·ReportGameListener: 환경별 배치(최대 50개)를 차례로 놓고 돌린다.
// Furnace 차이: 배치의 구조물 칸을 모두 붙잡아 한 region 에 모은 뒤 그 region 스레드에서 틱마다 돈다(바닐라는 서버 스레드).
package org.domi.furnace.server.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.domi.furnace.api.sched.ScheduledTask;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort({"net.minecraft.gametest.framework.GameTestRunner", "net.minecraft.gametest.framework.GameTestTicker",
        "net.minecraft.gametest.framework.StructureGridSpawner", "net.minecraft.gametest.framework.GameTestBatchFactory",
        "net.minecraft.gametest.framework.ReportGameListener", "net.minecraft.gametest.framework.LogTestReporter"})
public final class GameTestRunner {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    private static final int MAX_PER_BATCH = 50;
    /** GameTestTicker.SINGLETON: 지금 도는 러너 하나. */
    private static final AtomicReference<GameTestRunner> CURRENT = new AtomicReference<>();

    public interface BatchListener {
        void batchStarting(String environment, int index);
    }

    private record Batch(String environment, int index, List<GameTestInfo> infos) {}

    /** 새 시험을 놓는 격자. null 이면 새로 놓을 수 없다. */
    public static final class Grid {
        private final Pos first;
        private final int perRow;
        private final boolean clearOnBatch;
        private int nextX, nextY, nextZ, count;
        private AABB rowBounds;
        private final List<GameTestInfo> lastBatch = new ArrayList<>();

        public Grid(Pos first, int perRow, boolean clearOnBatch) {
            this.first = first;
            this.perRow = perRow;
            this.clearOnBatch = clearOnBatch;
            restart();
        }

        private void restart() {
            nextX = first.x();
            nextY = first.y();
            nextZ = first.z();
            rowBounds = new AABB(nextX, nextY, nextZ, nextX + 1, nextY + 1, nextZ + 1);
        }

        private void advance(AABB bounds) {
            rowBounds = new AABB(Math.min(rowBounds.minX(), bounds.minX()), Math.min(rowBounds.minY(), bounds.minY()), Math.min(rowBounds.minZ(), bounds.minZ()),
                    Math.max(rowBounds.maxX(), bounds.maxX()), Math.max(rowBounds.maxY(), bounds.maxY()), Math.max(rowBounds.maxZ(), bounds.maxZ()));
            nextX += (int) (bounds.maxX() - bounds.minX()) + 5;
            if (++count >= perRow) {
                count = 0;
                nextZ += (int) (rowBounds.maxZ() - rowBounds.minZ()) + 6;
                nextX = first.x();
                rowBounds = new AABB(nextX, nextY, nextZ, nextX + 1, nextY + 1, nextZ + 1);
            }
        }
    }

    private final ServerCore server;
    private final World world;
    private final Grid grid;
    private final boolean haltOnError;
    private final int batchSize;
    private final List<GameTestInfo> all = new ArrayList<>();
    private final List<BatchListener> batchListeners = new ArrayList<>();
    private final List<GameTestInfo> reruns = new ArrayList<>();
    private List<Batch> batches;
    private String environment;
    private volatile boolean stopped = true;
    private volatile ScheduledTask task;

    private GameTestRunner(ServerCore server, World world, List<List<GameTestInfo>> groups, Grid grid, boolean haltOnError, int batchSize) {
        this.server = server;
        this.world = world;
        this.grid = grid;
        this.haltOnError = haltOnError;
        this.batchSize = batchSize;
        List<Batch> made = new ArrayList<>();
        if (groups == null) {
            batches = made;
            return;
        }
        for (List<GameTestInfo> g : groups) {
            made.add(new Batch(g.get(0).test.environment(), g.get(0).extraRotation, g));
            all.addAll(g);
        }
        batches = made;
        for (GameTestInfo info : all) info.listeners.add(new Report());
    }

    /** 환경별로 묶고 batchSize 씩 나눈다. */
    public static GameTestRunner of(ServerCore server, World world, List<GameTestInfo> infos, Grid grid) {
        GameTestRunner r = new GameTestRunner(server, world, null, grid, false, MAX_PER_BATCH);
        r.all.addAll(infos);
        for (GameTestInfo info : infos) info.listeners.add(r.new Report());
        r.batches = r.batch(infos);
        return r;
    }

    /** /test verify: 배치를 직접 정하고, 하나라도 실패하면 멈춘다. */
    public static GameTestRunner verify(ServerCore server, World world, List<List<GameTestInfo>> groups, Grid grid) {
        return new GameTestRunner(server, world, groups, grid, true, 100);
    }

    private List<Batch> batch(List<GameTestInfo> infos) {
        Map<String, List<GameTestInfo>> byEnvironment = new LinkedHashMap<>();
        for (GameTestInfo info : infos) byEnvironment.computeIfAbsent(info.test.environment(), k -> new ArrayList<>()).add(info);
        List<Batch> out = new ArrayList<>();
        byEnvironment.forEach((env, list) -> {
            for (int i = 0, n = 0; i < list.size(); i += batchSize, n++)
                out.add(new Batch(env, n, List.copyOf(list.subList(i, Math.min(list.size(), i + batchSize)))));
        });
        return out;
    }

    public List<GameTestInfo> infos() { return all; }

    public void addBatchListener(BatchListener l) { batchListeners.add(l); }

    public void start() {
        GameTestRunner old = CURRENT.getAndSet(this);
        if (old != null && old != this) old.stop();
        stopped = false;
        runBatch(0);
    }

    /** GameTestTicker.clear: 도는 러너를 멈춘다. */
    public static void stopCurrent() {
        GameTestRunner r = CURRENT.getAndSet(null);
        if (r != null) r.stop();
    }

    private void stop() {
        stopped = true;
        cancelTask();
        endEnvironment();
    }

    private void cancelTask() {
        ScheduledTask t = task;
        if (t != null) t.cancel();
        task = null;
    }

    void rerun(GameTestInfo info) {
        GameTestInfo copy = info.copyReset();
        for (GameTestInfo.Listener l : List.copyOf(info.listeners)) l.addedForRerun(info, copy, this);
        all.add(copy);
        reruns.add(copy);
        if (stopped) runReruns();
    }

    private void runReruns() {
        if (!reruns.isEmpty()) {
            log.info("Starting re-run of tests: {}", String.join(", ", reruns.stream().map(GameTestInfo::id).toList()));
            batches = batch(new ArrayList<>(reruns));
            reruns.clear();
            stopped = false;
            runBatch(0);
        } else {
            batches = List.of();
            stopped = true;
        }
    }

    private void runBatch(int index) {
        if (stopped) return;
        if (index >= batches.size()) {
            endEnvironment();
            runReruns();
            return;
        }
        Batch batch = batches.get(index);
        clearLastBatch().thenCompose(v -> spawnAll(batch)).thenCompose(spawned -> {
            if (spawned.isEmpty()) {
                run(batch, index, spawned, null);
                return CompletableFuture.<Void>completedFuture(null);
            }
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (GameTestInfo info : spawned) {
                int[] b = info.blockEntity().structureBox();
                Pos p = info.testBlockPos();
                minX = Math.min(minX, Math.min(b[0] - 1, p.x()));
                minZ = Math.min(minZ, Math.min(b[2] - 1, p.z()));
                maxX = Math.max(maxX, Math.max(b[3] + 1, p.x()));
                maxZ = Math.max(maxZ, Math.max(b[5] + 1, p.z()));
            }
            Pos anchor = spawned.get(0).testBlockPos();
            return world.whenAreaTogether(minX >> 4, minZ >> 4, maxX >> 4, maxZ >> 4).thenCompose(x ->
                    EntityOps.atRegion(world, anchor.x(), anchor.z(), region -> {
                        run(batch, index, spawned, anchor);
                        return null;
                    }));
        }).whenComplete((v, t) -> {
            if (t != null) {
                log.error(Lang.t("gametest.batch_failed"), t);
                stopped = true;
            }
        });
    }

    private void run(Batch batch, int index, List<GameTestInfo> spawned, Pos anchor) {
        if (stopped) return;
        log.info("Running test environment '{}' batch {} ({} tests)...", batch.environment, batch.index, spawned.size());
        if (!batch.environment.equals(environment)) {
            endEnvironment();
            environment = batch.environment;
            TestEnvironments.setup(server, world, TestRegistry.environment(environment));
        }
        for (BatchListener l : batchListeners) l.batchStarting(batch.environment, batch.index);
        Tracker tracker = new Tracker(spawned);
        tracker.listen(new GameTestInfo.Listener() {
            private void completed(GameTestRunner runner) {
                if (!tracker.isDone()) return;
                releaseForced();
                runner.cancelTask();
                // 지금 도는 틱이 끝난 뒤에 다음 배치를 놓는다
                world.chunkScheduler(anchor.x() >> 4, anchor.z() >> 4).execute(() -> runner.runBatch(index + 1));
            }

            @Override
            public void passed(GameTestInfo info, GameTestRunner runner) { completed(runner); }

            @Override
            public void failed(GameTestInfo info, GameTestRunner runner) {
                if (!haltOnError) {
                    completed(runner);
                    return;
                }
                releaseForced();
                stopped = true;
                runner.cancelTask();
                runner.endEnvironment();
                CURRENT.compareAndSet(runner, null);
            }
        });
        if (spawned.isEmpty()) return;
        List<GameTestInfo> ticking = new ArrayList<>(spawned);
        task = world.chunkScheduler(anchor.x() >> 4, anchor.z() >> 4).runAtFixedRate(() -> {
            EntityOps.atRegionQuick(world, anchor.x(), anchor.z(), region -> {
                for (GameTestInfo info : ticking) {
                    if (stopped) break;
                    info.tick((RegionLevel) region.level(), this);
                }
                ticking.removeIf(GameTestInfo::isDone);
                return null;
            });
        }, 1, 1);
    }

    /** 바닐라는 배치가 끝나면 그 차원의 강제 로드 청크를 모두 놓는다(/forceload 로 잡은 것까지). */
    private void releaseForced() {
        for (long key : world.forcedChunks().sortedKeys())
            world.setChunkForced(org.domi.furnace.server.world.ForcedChunks.xOf(key), org.domi.furnace.server.world.ForcedChunks.zOf(key), false);
    }

    private CompletableFuture<Void> clearLastBatch() {
        CompletableFuture<Void> f = CompletableFuture.completedFuture(null);
        if (grid == null || !grid.clearOnBatch) return f;
        for (GameTestInfo info : grid.lastBatch) {
            if (info.blockEntity() == null) continue;
            int[] box = info.blockEntity().structureBox();
            f = f.thenCompose(v -> TestArea.clearSpace(world, box));
        }
        grid.lastBatch.clear();
        grid.restart();
        return f;
    }

    private CompletableFuture<List<GameTestInfo>> spawnAll(Batch batch) {
        List<GameTestInfo> spawned = new ArrayList<>();
        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
        for (GameTestInfo info : batch.infos) {
            chain = chain.thenCompose(v -> spawn(info).thenAccept(ok -> {
                if (ok) spawned.add(info);
            }));
        }
        return chain.thenApply(v -> spawned);
    }

    private CompletableFuture<Boolean> spawn(GameTestInfo info) {
        boolean existing = info.testBlockPos() != null;
        if (!existing && grid == null) return CompletableFuture.completedFuture(false);
        Pos pos = existing ? info.testBlockPos() : new Pos(grid.nextX, grid.nextY, grid.nextZ);
        info.testBlockPos(pos);
        int cx = pos.x() >> 4, cz = pos.z() >> 4;
        world.setChunkForced(cx, cz, true);
        return world.whenAreaTogether(cx, cz, cx, cz)
                .thenCompose(v -> EntityOps.atRegion(world, pos.x(), pos.z(), region -> info.prepare((RegionLevel) region.level())))
                .thenCompose(f -> f)
                .thenApply(ok -> {
                    if (!ok) return false;
                    info.startExecution(1);
                    if (!existing) {
                        grid.advance(info.blockEntity().structureBounds());
                        grid.lastBatch.add(info);
                    }
                    return true;
                });
    }

    private void endEnvironment() {
        String env = environment;
        environment = null;
        if (env != null) TestEnvironments.teardown(server, world, TestRegistry.environment(env));
    }

    /** say: 그 차원의 모든 플레이어에게. */
    private void say(org.domi.furnace.api.text.TextColor color, String message) {
        Text t = Text.text(message).color(color);
        for (Player p : world.onlinePlayers()) p.sendSystemMessage(t, false);
    }

    /** 시험 하나(다시 돌린 것까지)의 결과 알림과 다시 돌리기. */
    private final class Report implements GameTestInfo.Listener {
        private int attempts, successes;

        @Override
        public void structureLoaded(GameTestInfo info) { attempts++; }

        @Override
        public void addedForRerun(GameTestInfo info, GameTestInfo copy, GameTestRunner runner) { copy.listeners.add(this); }

        private void retry(GameTestInfo info, GameTestRunner runner, boolean passed) {
            GameTestInfo.Retry retry = info.retry;
            String s = String.format("[Run: %4d, Ok: %4d, Fail: %4d", attempts, successes, attempts - successes);
            if (!retry.unlimited()) s = s + String.format(", Left: %4d", retry.tries() - attempts);
            String line = String.format("%-53s%s", s + "]", info.id() + " " + (passed ? "passed" : "failed") + "! " + info.runTimeMillis() + "ms");
            if (passed) reportPassed(info, line);
            else say(NamedTextColor.RED, line);
            if (retry.hasTriesLeft(attempts, successes)) runner.rerun(info);
        }

        @Override
        public void passed(GameTestInfo info, GameTestRunner runner) {
            successes++;
            if (info.retry.hasRetries()) {
                retry(info, runner, true);
            } else if (!info.isFlaky()) {
                reportPassed(info, info.id() + " passed! (" + info.runTimeMillis() + "ms)");
            } else if (successes >= info.test.requiredSuccesses()) {
                reportPassed(info, info.id() + " passed " + successes + " times of " + attempts + " attempts.");
            } else {
                say(NamedTextColor.GREEN, "Flaky test " + info.id() + " succeeded, attempt: " + attempts + " successes: " + successes);
                runner.rerun(info);
            }
        }

        @Override
        public void failed(GameTestInfo info, GameTestRunner runner) {
            if (!info.isFlaky()) {
                reportFailure(info, info.error().description);
                if (info.retry.hasRetries()) retry(info, runner, false);
                return;
            }
            String s = "Flaky test " + info.id() + " failed, attempt: " + attempts + "/" + info.test.maxAttempts();
            if (info.test.requiredSuccesses() > 1) s = s + ", successes: " + successes + " (" + info.test.requiredSuccesses() + " required)";
            say(NamedTextColor.YELLOW, s);
            if (info.test.maxAttempts() - attempts + successes >= info.test.requiredSuccesses()) {
                runner.rerun(info);
            } else {
                reportFailure(info, Text.text("Not enough successes: " + successes + " out of " + attempts + " attempts. Required successes: "
                        + info.test.requiredSuccesses() + ". max attempts: " + info.test.maxAttempts() + "."));
            }
        }
    }

    private void reportPassed(GameTestInfo info, String line) {
        atBlock(info, (be, level) -> be.setSuccess(level));
        say(NamedTextColor.GREEN, line);
    }

    private void reportFailure(GameTestInfo info, Text description) {
        atBlock(info, (be, level) -> be.setErrorMessage(description, level));
        String message = description.getString();
        say(info.isRequired() ? NamedTextColor.RED : NamedTextColor.YELLOW,
                (info.isRequired() ? "" : "(optional) ") + info.id() + " failed! " + message);
        Pos p = info.testBlockPos();
        String at = p == null ? "?" : p.x() + ", " + p.y() + ", " + p.z();
        if (info.isRequired()) log.error("{} failed at {}! {}", info.id(), at, message);
        else log.warn("(optional) {} failed at {}. {}", info.id(), at, message);
    }

    private interface BlockAction {
        void run(org.domi.furnace.server.block.entity.TestInstanceBlockEntity be, RegionLevel level);
    }

    private void atBlock(GameTestInfo info, BlockAction action) {
        Pos p = info.testBlockPos();
        if (p == null) return;
        EntityOps.atRegionQuick(world, p.x(), p.z(), region -> {
            RegionLevel level = (RegionLevel) region.level();
            if (level.getBlockEntity(p) instanceof org.domi.furnace.server.block.entity.TestInstanceBlockEntity be) action.run(be, level);
            return null;
        });
    }

    /** MultipleTestTracker. */
    public static final class Tracker {
        private final List<GameTestInfo> tests = new ArrayList<>();
        private final List<GameTestInfo.Listener> listeners = new ArrayList<>();

        public Tracker(List<GameTestInfo> infos) { tests.addAll(infos); }

        public void add(GameTestInfo info) {
            tests.add(info);
            info.listeners.addAll(listeners);
        }

        public void listen(GameTestInfo.Listener l) {
            listeners.add(l);
            for (GameTestInfo t : tests) t.listeners.add(l);
        }

        public int total() { return tests.size(); }

        public boolean isDone() { return tests.stream().allMatch(GameTestInfo::isDone); }

        public long failedRequired() { return tests.stream().filter(t -> t.hasFailed() && t.isRequired()).count(); }

        public long failedOptional() { return tests.stream().filter(t -> t.hasFailed() && !t.isRequired()).count(); }

        /** [ _+xX] : 시작 전·도는 중·성공·선택 실패·필수 실패. */
        public String progressBar() {
            StringBuilder sb = new StringBuilder("[");
            for (GameTestInfo t : tests)
                sb.append(!t.hasStarted() ? ' ' : t.hasSucceeded() ? '+' : t.hasFailed() ? (t.isRequired() ? 'X' : 'x') : '_');
            return sb.append(']').toString();
        }
    }

    /** /test 가 결과를 알리는 곳까지 붙여 시작한다(TestCommand.trackAndStartRunner). */
    public void startAndReport(CommandSource source) {
        addBatchListener((env, index) -> source.sendSuccess(() -> Text.translatable("commands.test.batch.starting", env, index), true));
        Tracker tracker = new Tracker(all);
        tracker.listen(new GameTestInfo.Listener() {
            private void summary() {
                if (!tracker.isDone()) return;
                source.sendSuccess(() -> Text.translatable("commands.test.summary", tracker.total()).color(NamedTextColor.WHITE), true);
                long required = tracker.failedRequired(), optional = tracker.failedOptional();
                if (required > 0) source.sendFailure(Text.translatable("commands.test.summary.failed", required));
                else source.sendSuccess(() -> Text.translatable("commands.test.summary.all_required_passed").color(NamedTextColor.GREEN), true);
                if (optional > 0) source.sendSystemMessage(Text.translatable("commands.test.summary.optional_failed", optional));
            }

            @Override
            public void passed(GameTestInfo info, GameTestRunner runner) { summary(); }

            @Override
            public void failed(GameTestInfo info, GameTestRunner runner) { summary(); }

            @Override
            public void addedForRerun(GameTestInfo info, GameTestInfo copy, GameTestRunner runner) { tracker.add(copy); }
        });
        tracker.listen(new GameTestInfo.Listener() {
            @Override
            public void failed(GameTestInfo info, GameTestRunner runner) { FailedTests.remember(info.id()); }
        });
        start();
    }
}

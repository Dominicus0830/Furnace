// 바닐라 GameTestInfo: 시험 하나의 실행 상태. 구조물을 놓은 뒤 러너가 그 region 에서 틱마다 돌린다.
package org.domi.furnace.server.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.TestInstanceBlockEntity;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;

@VanillaPort("net.minecraft.gametest.framework.GameTestInfo")
public final class GameTestInfo {

    /** RetryOptions: tries 1 미만이면 끝없이. */
    public record Retry(int tries, boolean haltOnFailure) {
        public static final Retry NONE = new Retry(1, true);

        boolean unlimited() { return tries < 1; }

        boolean hasTriesLeft(int attempts, int successes) {
            boolean failed = attempts != successes;
            return (unlimited() || attempts < tries) && (!failed || !haltOnFailure);
        }

        boolean hasRetries() { return tries != 1; }
    }

    public interface Listener {
        default void structureLoaded(GameTestInfo info) {}

        default void passed(GameTestInfo info, GameTestRunner runner) {}

        default void failed(GameTestInfo info, GameTestRunner runner) {}

        default void addedForRerun(GameTestInfo info, GameTestInfo copy, GameTestRunner runner) {}
    }

    /** 시험 실패. assertion 이면 메시지에 틱이 붙는다(GameTestAssertException). */
    static final class Failure extends RuntimeException {
        final transient Text description;

        Failure(Text description) {
            super(description.getString(), null, false, false);
            this.description = description;
        }
    }

    public final TestDefinitions.Instance test;
    final World world;
    final int extraRotation;
    final Retry retry;
    final List<Listener> listeners = new ArrayList<>();
    private Pos testBlockPos;
    private TestInstanceBlockEntity blockEntity;
    private int tickCount;
    private boolean started;
    private boolean done;
    private Failure error;
    private Runnable eachTick;

    public GameTestInfo(TestDefinitions.Instance test, int extraRotation, World world, Retry retry) {
        this.test = test;
        this.extraRotation = extraRotation;
        this.world = world;
        this.retry = retry;
    }

    public String id() { return test.id(); }

    public boolean isRequired() { return test.required(); }

    public boolean isFlaky() { return test.maxAttempts() > 1; }

    public Pos testBlockPos() { return testBlockPos; }

    public void testBlockPos(Pos pos) { this.testBlockPos = pos; }

    TestInstanceBlockEntity blockEntity() { return blockEntity; }

    public boolean hasSucceeded() { return done && error == null; }

    public boolean hasFailed() { return error != null; }

    public boolean hasStarted() { return started; }

    public boolean isDone() { return done; }

    Failure error() { return error; }

    /** 바닐라는 시험 시계(Stopwatch)를 켜지 않아 늘 0 이다. */
    long runTimeMillis() { return 0; }

    GameTestInfo copyReset() {
        GameTestInfo copy = new GameTestInfo(test, extraRotation, world, retry);
        copy.testBlockPos = testBlockPos;
        return copy;
    }

    void startExecution(int delay) {
        tickCount = -(test.setupTicks() + delay + 1);
    }

    /** 시험 구조물의 크기(없으면 1×1×1). */
    static int[] structureSize(World world, TestDefinitions.Instance test) {
        ResourceId id = ResourceId.tryParse(test.structure());
        StructureTemplate t = id == null ? null : TemplateManager.forWorld(world.worldDir(), world.blockRegistry()).get(id).orElse(null);
        return t == null ? null : new int[] {t.sizeX, t.sizeY, t.sizeZ};
    }

    /**
     * prepareTestStructure: testBlockPos(이 region 것)에 시험 인스턴스 블록을 놓고 구조물을 놓는다. 블록을 못 놓았으면 거짓.
     */
    CompletableFuture<Boolean> prepare(RegionLevel level) {
        level.setBlockAndUpdate(testBlockPos, B.defaultState(B.id("test_instance_block")));
        if (!(level.getBlockEntity(testBlockPos) instanceof TestInstanceBlockEntity be)) return CompletableFuture.completedFuture(false);
        int[] size = structureSize(world, test);
        if (size == null) size = new int[] {1, 1, 1};
        be.set(new TestInstanceBlockEntity.Data(test.id(), size[0], size[1], size[2], extraRotation, false,
                TestInstanceBlockEntity.Status.CLEARED, null), level);
        blockEntity = be;
        return be.placeStructure(level).thenCompose(ok -> be.onSelf(level, l -> {
            if (!ok) fail(Text.translatable("test.error.structure.failure", be.testName().getString()), false);
            be.encaseStructure(l);
            int[] b = be.structureBox();
            l.blockTicks().clearArea(b[0], b[1], b[2], b[3], b[4], b[5]);
            l.clearBlockEvents(b[0], b[1], b[2], b[3], b[4], b[5]);
            for (Listener listener : List.copyOf(listeners)) listener.structureLoaded(this);
        })).thenApply(v -> true);
    }

    void tick(RegionLevel level, GameTestRunner runner) {
        if (done) return;
        if (blockEntity == null) fail(Text.translatable("test.error.missing_block_entity"), false);
        if (error != null) finish();
        tickInternal(level);
        if (done) {
            for (Listener listener : List.copyOf(listeners)) {
                if (error != null) listener.failed(this, runner);
                else listener.passed(this, runner);
            }
        }
    }

    private void tickInternal(RegionLevel level) {
        tickCount++;
        if (tickCount < 0) return;
        if (!started) startTest(level);
        if (eachTick != null && tickCount < test.maxTicks()) {
            try {
                eachTick.run();
            } catch (Failure f) {
                error = f;
            } catch (Exception e) {
                unknown(e);
            }
        }
        if (tickCount > test.maxTicks()) error = new Failure(Text.translatable("test.error.timeout.no_result", test.maxTicks()));
    }

    private void startTest(RegionLevel level) {
        started = true;
        if (blockEntity == null) return;
        blockEntity.setRunning(level);
        try {
            TestBehaviors.run(this, level);
        } catch (Failure f) {
            error = f;
        } catch (Exception e) {
            unknown(e);
        }
    }

    private void unknown(Exception e) { error = new Failure(Text.translatable("test.error.unknown", String.valueOf(e.getMessage()))); }

    void onEachTick(Runnable check) { this.eachTick = check; }

    /** assertion 이면 "test.error.tick"(메시지, 틱)로 감싼다. */
    void fail(Text message, boolean assertion) {
        error = new Failure(assertion ? Text.translatable("test.error.tick", message, tickCount) : message);
    }

    Failure assertion(Text message) { return new Failure(Text.translatable("test.error.tick", message, tickCount)); }

    private void finish() {
        done = true;
    }

    void succeed(RegionLevel level) {
        if (error != null) return;
        finish();
        var box = blockEntity.structureBounds().inflate(1.0);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, en -> true)) e.discard();
    }
}

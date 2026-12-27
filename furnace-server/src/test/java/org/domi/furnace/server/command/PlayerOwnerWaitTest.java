// 명령이 플레이어의 region 을 기다리는 규칙: 차원 이동·접속 중이면 잠깐 기다리고, 엔딩 화면을 보는 중이면(되살아날 때까지 어느 region 에도 없다) 바로 실패한다.
package org.domi.furnace.server.command;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.TestPlayers;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerOwnerWaitTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
    }

    @AfterEach
    void tearDown() throws Exception {
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    /** region 에 없는 플레이어에게 쓴 명령이 실패할 때까지 걸린 밀리초. */
    private long failsAfter(boolean credits) throws Exception {
        Player p = TestPlayers.survival(new GameEvents() { });
        p.wonGame = credits;
        var failed = new CompletableFuture<Void>();
        long t = System.nanoTime();
        EntityOps.runOnPlayerOwner(CommandSource.console(core), p, r -> failed.completeExceptionally(new AssertionError("region 에 있다")), () -> failed.complete(null));
        failed.get(20, TimeUnit.SECONDS);
        return (System.nanoTime() - t) / 1_000_000;
    }

    @Test
    void creditsScreenFailsAtOnceWhileOthersAreAwaited() throws Exception {
        failsAfter(true);   // 첫 청크를 여는 시간은 빼고 잰다
        long credits = failsAfter(true), moving = failsAfter(false);
        assertTrue(moving >= 1500, "차원 이동 중일 수 있으면 기다린다: " + moving);
        assertTrue(credits < moving / 2, "엔딩 화면이면 바로: " + credits);
    }
}

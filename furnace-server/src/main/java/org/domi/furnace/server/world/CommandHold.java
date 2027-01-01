// 명령 큐가 컨텍스트 하나(함수 하나)를 도는 동안 만진 region 을 끝까지 쥔다 — 바닐라처럼 함수 도중에 그 region 의 틱이 끼지 않게(O11 P-O11-11).
// 바닐라·Paper 는 함수가 끝날 때까지 서버 전체가 선다. 여기서는 함수가 처음 만질 때 그 region 의 틱이 끝나기를 기다렸다가 빌리고(RegionBorrow), 함수가 끝나면
// 한꺼번에 돌려준다. 만지지 않은 region 은 계속 돈다. 쥔 동안 region 에 보내던 작업은 이 자리에서 보낸 순서대로 돌고, 전역 스레드로 돌아오던 후속 단계도 이 자리에서 잇는다.
// 정말로 기다려야 하는 명령(청크 생성·디스크 등)은 할 일이 떨어진 채 컨텍스트가 멈춘 것이므로 region 을 돌려주고, 이어질 때 다시 쥔다.
// 끄기: furnace.properties 의 commands.region-drain=false(예전처럼 접근마다 region 에 보낸다).
package org.domi.furnace.server.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.domi.furnace.api.sched.GlobalScheduler.RegionAccess;
import org.domi.furnace.server.config.OperatorOptions;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.sched.GlobalThread;
import org.slf4j.LoggerFactory;

public final class CommandHold implements AutoCloseable {

    /** 전역 스레드마다 지금 열린 것(없으면 null). */
    private static final ThreadLocal<CommandHold> CURRENT = new ThreadLocal<>();

    private record Sent(Regionizer rz, long chunkKey, Consumer<Region> task) {}

    private final RegionAccess access;
    /** region 작업이 도는 동안 보낸 region 작업 — 그 작업이 끝난 뒤 보낸 순서대로(예전 대기열과 같은 순서). */
    private final ArrayDeque<Sent> sent = new ArrayDeque<>();
    /** 전역 스레드로 돌아오는 후속 단계 — 지금 하던 전역 코드가 끝난 뒤 {@link #drain} 이 돌린다. */
    private final ArrayDeque<Runnable> deferred = new ArrayDeque<>();
    /** 이미 쥐고 먼저 와 있던 급한 작업을 비운 region. */
    private final List<Region> ready = new ArrayList<>();
    private boolean running, draining;

    private CommandHold(RegionAccess access) { this.access = access; }

    /** 명령 큐가 컨텍스트를 돌기 시작할 때, 또는 여러 컨텍스트를 한 틱 안에 잇는 쪽(#tick·#load 함수 묶음)이 바깥에서. 전역 스레드가 아니거나, 이미 열려 있거나, 꺼져 있으면 null. region 은 만질 때 쥔다 — 안 만지는 명령에는 비용이 없다. */
    public static CommandHold open() {
        if (!GlobalThread.isGlobalThread() || CURRENT.get() != null || !OperatorOptions.current().commandRegionDrain()) return null;
        CommandHold h = new CommandHold(RegionBorrow.open());
        CURRENT.set(h);
        return h;
    }

    /** 이 스레드에 열려 있으면 후속 단계를 맡고 참. 아니면 거짓 — 부른 쪽이 전역 스레드에 보낸다. */
    public static boolean defer(Runnable r) {
        CommandHold h = CURRENT.get();
        if (h == null) return false;
        h.deferred.add(r);
        return true;
    }

    /** 이 스레드에 열려 있으면 맡은 후속 단계를 다 돌린다(도는 동안 새로 맡은 것까지). 후속 단계 안에서 다시 불리면 아무것도 안 한다 — 바깥 것이 이어 돌린다. */
    public static void drain() {
        CommandHold h = CURRENT.get();
        if (h == null || h.draining) return;
        h.draining = true;
        try {
            for (Runnable r; (r = h.deferred.poll()) != null; ) {
                try {
                    r.run();
                } catch (Throwable t) {
                    LoggerFactory.getLogger(CommandHold.class).error(Lang.t("cmdqueue.complete-failed"), t);
                }
            }
        } finally {
            h.draining = false;
        }
    }

    @Override
    public void close() {
        drain();   // 묶음의 끝에서 맡은 후속 단계가 남지 않게(바깥에서 연 쪽은 명령 큐 밖의 코드도 이 안에서 돌린다)
        CURRENT.set(null);
        access.close();
    }

    /** 명령 범위에서 region 에 보내는 작업을 맡는다(Regionizer.enqueue). 맡았으면 참. */
    static boolean take(Regionizer rz, long chunkKey, Consumer<Region> task) {
        CommandHold h = CURRENT.get();
        if (h == null) return false;
        h.sent.add(new Sent(rz, chunkKey, task));
        h.runSent();
        return true;
    }

    private void runSent() {
        if (running) return;
        running = true;
        try {
            for (Sent s; (s = sent.poll()) != null; ) run(s);
        } finally {
            running = false;
        }
    }

    private void run(Sent s) {
        int cx = Regionizer.chunkX(s.chunkKey), cz = Regionizer.chunkZ(s.chunkKey);
        Region r = s.rz.ownerForTask(cx, cz);
        if (r != null && !r.isOwnerThread()) r = RegionBorrow.claim(() -> s.rz.ownerOf(cx, cz)) ? s.rz.ownerOf(cx, cz) : null;
        if (r == null) {   // 닫힌 월드거나 빌리지 못했다(서로 기다림 등) — 예전처럼 보낸다
            s.rz.enqueue(s.chunkKey, s.task, true, true);
            return;
        }
        makeReady(r);
        r.runHeldTask(s.task);
    }

    private void makeReady(Region r) {
        for (Region x : ready) if (x == r) return;
        ready.add(r);
        r.runEarlierUrgent();   // 이 컨텍스트보다 먼저 보낸 명령 작업이 앞선다
    }

    /** region 마다 한 번 도는 작업(선택자 @e 등)을 맡는다: 모든 region 을 먼저 쥐고 차례로 돌린다. 하나라도 못 쥐면 null(예전처럼 보낸다). */
    static List<Region> claimAll(Regionizer rz) {
        CommandHold h = CURRENT.get();
        if (h == null || h.running) return null;
        List<Region> all = rz.regionsSnapshot();
        rz.wantAll(all, true);   // 하나씩 기다리는 동안 나머지가 새 틱을 시작하지 않게 — 기다림이 합이 아니라 가장 긴 틱 하나가 된다
        try {
            Set<Region> held = new LinkedHashSet<>();
            for (Region r : all) {
                if (Regionizer.live(r) == null || !Regionizer.live(r).alive) continue;   // 사라진 region
                if (!RegionBorrow.claim(() -> Regionizer.live(r))) return null;
            }
            for (Region r : all) {   // 기다리는 사이 합쳐졌을 수 있다
                Region now = Regionizer.live(r);
                if (now != null && now.alive) held.add(now);
            }
            for (Region r : held) h.makeReady(r);
            return new ArrayList<>(held);
        } finally {
            rz.wantAll(all, false);
        }
    }
}

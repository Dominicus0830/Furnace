// 나간 플레이어는 곧 버려져야 한다: 예약(자동 저장 5분·keep-alive 15초·첫 스폰 시한)이나 표가 붙들면 드나들 때마다 플레이어 하나(약 0.7MB)가 쌓인다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class QuitReleasesPlayerTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().configurePersistence(6000, 100);   // 운영 기본 자동 저장 주기(5분) — 시험 기본은 꺼짐이라 예약이 생기지 않는다
        core.world().startTicking();
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private static boolean until(BooleanSupplier c, int tries, boolean gc) throws InterruptedException {
        for (int i = 0; i < tries && !c.getAsBoolean(); i++) {
            if (gc) System.gc();
            Thread.sleep(gc ? 100 : 10);
        }
        return c.getAsBoolean();
    }

    private WeakReference<Player> joinAndQuit(String name) throws Exception {
        WeakReference<Player> ref;
        java.util.UUID id;
        try (TestClient c = TestClient.join(port, name)) {
            id = c.uuid;
            assertTrue(until(() -> core.playerByUuid(id) != null && core.playerByUuid(id).ownerRegion != null, 1000, false), "월드에 들어온다");
            ref = new WeakReference<>(core.playerByUuid(id));
        }
        assertTrue(until(() -> core.playerByUuid(id) == null, 1000, false), "나간다");
        return ref;
    }

    @Test
    void playersWhoLeftAreCollected() throws Exception {
        List<WeakReference<Player>> gone = new ArrayList<>();
        for (int i = 0; i < 4; i++) gone.add(joinAndQuit("Leak" + i));
        assertTrue(until(() -> gone.stream().allMatch(r -> r.get() == null), 80, true),
                () -> "나간 플레이어 " + gone.stream().filter(r -> r.get() != null).count() + "/" + gone.size() + " 명을 아직 붙들고 있다");
    }

    /** 모두 나간 뒤에는 접속자를 찾는 일이 없다 — 마지막으로 만든 색인·목록이 옛 접속자를 들고 기다리지 않는다. */
    @Test
    void lookupsMadeWhileOnlineDoNotKeepTheLastPlayers() throws Exception {
        List<WeakReference<Player>> gone = List.of(lookUpAndQuit("LastOne"));
        assertTrue(until(() -> core.world().onlineArray().length == 0, 1000, false), "나간다");
        assertTrue(until(() -> gone.get(0).get() == null, 80, true), "마지막 접속자를 색인이나 목록이 아직 붙들고 있다");
    }

    private WeakReference<Player> lookUpAndQuit(String name) throws Exception {
        try (TestClient c = TestClient.join(port, name)) {
            assertTrue(until(() -> core.playerByUuid(c.uuid) != null && core.playerByUuid(c.uuid).ownerRegion != null, 1000, false), "월드에 들어온다");
            assertEquals(1, core.plugins().onlinePlayers().size());
            return new WeakReference<>(core.playerByUuid(c.uuid));
        }
    }
}

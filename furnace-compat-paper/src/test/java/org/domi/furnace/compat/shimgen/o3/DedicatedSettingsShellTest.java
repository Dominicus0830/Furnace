package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-17 전용 서버 설정 보기(DedicatedServer.settings 리다이렉트) 정답기. 바닐라 기본값과 다른 server.properties 로 띄운 서버에서 Paper
 * {@code DedicatedServer} 몸통이 낸 값이 바닐라 해석(같은 키·같은 계산)과 같은지, NMS 로 바꾼 값이 Furnace 서버 설정에 들어가는지,
 * jopt-simple 없이(명령줄 옵션 = null) 도는지 본다.
 */
@Tag("full-shells")
class DedicatedSettingsShellTest {

    /** 바닐라 DedicatedServer 가 위 server.properties 로 내는 값(엔티티 추적 거리 = 64 × 150 / 100). */
    static final String WANT = """
            isCommandBlockEnabled=true
            isSpawningMonsters=false
            isSpawningAnimals=false
            areNpcsEnabled=false
            hidesOnlinePlayers=true
            repliesToStatus=false
            logIPs=false
            acceptsTransfers=true
            shouldRconBroadcast=false
            isEpollEnabled=false
            isHardcore=true
            getSpawnProtectionRadius=7
            getCompressionThreshold=128
            getOperatorUserPermissionLevel=3
            getFunctionCompilationLevel=4
            getRateLimitPacketsPerSecond=17
            getAbsoluteMaxWorldSize=1000
            getMaxChainedNeighborUpdates=5000
            getMaxTickLength=12345
            getScaledTrackingDistance(64)=96
            """;

    @Test
    void paperDedicatedServerBodiesReadTheServerProperties() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        String values, writes;
        boolean same;
        // 실행 서버는 jopt-simple 을 붙이지 않는다(바닐라 라이브러리 목록에만 있다) — 같은 조건으로 뺀다
        URL[] urls = ShimLoaderUrls.urls().stream().filter(u -> !u.getPath().contains("jopt-simple")).toArray(URL[]::new);
        try (URLClassLoader shim = new URLClassLoader("shim", urls, ClassLoader.getPlatformClassLoader())) {
            Class<?> sp = Class.forName(ShimDedicatedProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                values = (String) sp.getMethod("values").invoke(null);
                same = (boolean) sp.getMethod("sameWhileUnchanged").invoke(null);
                writes = (String) sp.getMethod("writes").invoke(null);
            } finally {
                sp.getMethod("close").invoke(null);
            }
            // 명령줄 옵션 형식은 서명에만 있다 — 실행 경로에 없는데도 위가 돌았다
            assertThrows(ClassNotFoundException.class, () -> Class.forName("joptsimple.OptionSet", false, shim));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        System.out.println("[dedicated-settings] values=" + values.lines().count() + " same=" + same + " writes=" + writes);
        assertEquals(WANT, values);
        assertTrue(same, "same DedicatedServerProperties while server.properties is unchanged");
        assertEquals("server player-idle-timeout=5 white-list=true | nms getPlayerIdleTimeout=5", writes);
    }
}

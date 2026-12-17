package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-17 엔티티 추적 방송(ChunkMap#broadcast·broadcastAndSend 손 몸통) 정답기. Paper 와 같게: 엔티티를 추적하는 플레이어는 받고, 추적 거리 밖은 못 받고,
 * 플레이어 엔티티면 자기 자신도 받는다(broadcastAndSend), 몹이면 보는 사람만.
 */
@Tag("full-shells")
class BroadcastShellTest {

    static final String WANT = """
            player event: self=true near=true far=false
            pig event: alice=true bob=true far=false
            """;

    @Test
    void paperBroadcastReachesTheTrackingPlayers() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        String got;
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> sp = Class.forName(ShimBroadcastProbe.class.getName(), true, shim);
            assertTrue(sp.getClassLoader() == shim, "shim probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            sp.getMethod("init").invoke(null);
            try {
                got = (String) sp.getMethod("run").invoke(null);
            } finally {
                sp.getMethod("close").invoke(null);
            }
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
        System.out.println("[broadcast] " + got.replace('\n', ';'));
        assertEquals(WANT, got);
    }
}

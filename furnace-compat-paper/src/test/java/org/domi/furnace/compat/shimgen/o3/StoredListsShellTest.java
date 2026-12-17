package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-17 관리자·차단·IP 차단·허용 목록(PlayerList.ops·bans·ipBans·whitelist 리다이렉트) 정답기. Paper 몸통으로 바꾼 것이 서버 목록(파일·Bukkit)에,
 * 서버 쪽으로 바꾼 것이 Paper 몸통에 바닐라 값 그대로 보이는지 본다. 관리자 단계 4 = 바닐라 op-permission-level 기본.
 */
@Tag("full-shells")
class StoredListsShellTest {

    static final String WANT = """
            op server: {"uuid":"00000000-0000-0000-0000-000000000001","name":"Alice","level":4,"bypassesPlayerLimit":false}
            op bukkit: true
            op paper isOp: true
            op paper level: 4
            deop server: null
            ban paper isBanned: true
            ban paper reason/source: griefing/Console
            ipban server: true
            ipban paper names: 10.1.2.3
            reload server: {"uuid":"00000000-0000-0000-0000-000000000004","name":"Dave"}
            reload paper isWhiteListed: true
            reload file: [{"uuid":"00000000-0000-0000-0000-000000000004","name":"Dave"}]
            """;

    @Test
    void paperListBodiesSeeTheServerLists() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        String got;
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> sp = Class.forName(ShimListsProbe.class.getName(), true, shim);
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
        System.out.println("[stored-lists] lines=" + got.lines().count() + " same=" + WANT.equals(got));
        assertEquals(WANT, got);
    }
}

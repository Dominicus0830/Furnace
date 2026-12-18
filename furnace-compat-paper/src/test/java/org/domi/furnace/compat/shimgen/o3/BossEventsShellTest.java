package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-18 MinecraftServer.customBossEvents 정답기: Paper getCustomBossEvents 몸통이 서버 보스바 목록(/bossbar·Bukkit 키 보스바와 같은 것)을
 * 비추는지, 값·색·이름·대상·저장·다시 읽기가 바닐라 CustomBossEvents 와 같은지 본다.
 */
@Tag("full-shells")
class BossEventsShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void customBossEventsMirrorServerBars() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(java.net.URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(BossEventsProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

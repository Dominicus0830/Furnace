package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 단계별 청크 목록·가까운 플레이어 표·자연 스폰 셈(2026-12-23, 설계 docs/compat/spawning-and-chunk-lists-2026-12-23.md) — 전체 껍데기 jar 로더에서({@link ShimSpawningProbe}).
 */
@Tag("full-shells")
class SpawningShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void wholeWorldValuesMatchTheServer() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimSpawningProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

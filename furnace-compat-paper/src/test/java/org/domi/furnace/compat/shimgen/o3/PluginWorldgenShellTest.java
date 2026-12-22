package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 플러그인이 만든 월드 생성기·구조물 시작점(2026-12-22, 설계 docs/compat/plugin-world-generation-2026-12-22.md): Paper 몸통이 서버와 같은 지형·조각을 낸다 — 전체 껍데기 jar 로더에서({@link ShimPluginWorldgenProbe}).
 */
@Tag("full-shells")
class PluginWorldgenShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void pluginMadeGeneratorsMatchTheServer() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimPluginWorldgenProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

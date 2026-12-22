package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 플러그인이 직접 만든 청크(2026-12-22, 설계 docs/compat/plugin-made-chunks-2026-12-22.md): 서버와 이어지지 않는 바닐라 청크로 움직인다 — 전체 껍데기 jar 로더에서({@link ShimPluginChunkProbe}).
 */
@Tag("full-shells")
class PluginChunkShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void pluginMadeChunksBehaveLikeVanilla() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimPluginChunkProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

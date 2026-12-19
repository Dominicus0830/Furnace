package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 플러그인이 만든 모루 창(2026-12-19): AnvilGUI 꼴·블록에 매인 맨 모루가 서버 모루 짝에 붙는가 — 전체 껍데기 jar 로더에서({@link ShimPluginAnvilProbe}). */
@Tag("full-shells")
class PluginAnvilShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void pluginAnvilsRunOnTheServerAnvil() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimPluginAnvilProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

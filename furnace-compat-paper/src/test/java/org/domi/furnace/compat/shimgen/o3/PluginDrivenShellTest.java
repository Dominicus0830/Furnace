package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 플러그인이 AbstractContainerMenu 를 직접 상속해 만든 창(2026-12-19, InvSee++ 꼴)이 서버 창으로 붙는가 — 전체 껍데기 jar 로더에서({@link ShimPluginDrivenProbe}). */
@Tag("full-shells")
class PluginDrivenShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void pluginMenusRunOnAServerWindow() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimPluginDrivenProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

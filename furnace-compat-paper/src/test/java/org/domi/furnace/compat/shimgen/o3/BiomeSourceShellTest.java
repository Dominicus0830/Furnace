package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 월드 생성기의 바이옴 원천이 바닐라와 같은 클래스이고 서버와 같은 바이옴을 고르는가(2026-12-23) — 전체 껍데기 jar 로더에서({@link ShimBiomeSourceProbe}). */
@Tag("full-shells")
class BiomeSourceShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void biomeSourcesMatchTheServer() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimBiomeSourceProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

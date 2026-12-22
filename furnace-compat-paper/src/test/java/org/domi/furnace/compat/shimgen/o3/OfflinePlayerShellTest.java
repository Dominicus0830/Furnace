package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 접속하지 않은 플레이어를 플러그인이 NMS 로 보고 고치는 길(InvSee++ 꼴) — 전체 껍데기 jar 로더에서({@link ShimOfflinePlayerProbe}). */
@Tag("full-shells")
class OfflinePlayerShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void pluginsMirrorAndEditThePlayerFile() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimOfflinePlayerProbe.class.getName(), true, shim);
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), (List<String>) p.getMethod("run").invoke(null));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

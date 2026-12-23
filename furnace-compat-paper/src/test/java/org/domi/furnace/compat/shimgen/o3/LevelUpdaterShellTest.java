package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 레벨의 이웃 갱신기·세계 경계 듣는 이·지도 든 사람 목록(2026-12-22)이 서버를 거치는가 —
 * 전체 껍데기 jar 로더에서({@link ShimLevelUpdaterProbe}, Paper 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class LevelUpdaterShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void neighborUpdatesBorderListenersAndMapHolders() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimLevelUpdaterProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

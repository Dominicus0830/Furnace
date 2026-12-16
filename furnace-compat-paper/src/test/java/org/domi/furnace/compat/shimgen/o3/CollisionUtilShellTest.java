package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * moonrise CollisionUtil(2026-12-16): 블록·엔티티 충돌 수집과 이동 깎기가 서버 이동(바닐라 collideBoundingBox)과 같은가 —
 * 전체 껍데기 jar 로더에서({@link ShimCollisionProbe}, 여러 상자 모양의 바닐라 격자는 껍데기에만 있다).
 */
@Tag("full-shells")
class CollisionUtilShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void collisionsMatchServerMovement() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimCollisionProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

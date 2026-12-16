package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * RandomState(2026-12-16): {@code ServerChunkCache#randomState()} 가 Paper create 로 만든 상태이고 노이즈 라우터·기후·광석 난수가 서버 생성기와 같은가 —
 * 전체 껍데기 jar 로더에서({@link ShimRandomStateProbe}, Paper 생성자·부트스트랩 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class RandomStateShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void randomStateMatchesTheServerGenerator() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimRandomStateProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

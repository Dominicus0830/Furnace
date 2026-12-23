package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 청크 스케줄러·자리·거리 관리자·관심 지점 묶음(2026-12-22)이 서버 청크를 읽고 티켓·관심 지점을 서버로 옮기는가 —
 * 전체 껍데기 jar 로더에서({@link ShimChunkHoldersProbe}, Paper 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class ChunkHoldersShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void holdersTicketsAndPoiReadTheServer() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimChunkHoldersProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

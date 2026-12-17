package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 청크의 구조물 보기(2026-12-17 레벨 shim 2부): ChunkAccess 의 구조물 시작점·참조 읽기와 그 위로 도는 Paper StructureManager 찾기가 서버 구조물과 같은가 —
 * 전체 껍데기 jar 로더에서({@link ShimStructureProbe}, StructureManager 의 Paper 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class StructureViewShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void chunkStructureViewsMatchTheServer() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimStructureProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

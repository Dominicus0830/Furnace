package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 디스크 저장소(2026-12-22, 설계 docs/compat/level-region-storage-2026-12-22.md): 플러그인이 만든 지역 파일·저장소는 Paper 몸통으로 바닐라 형식을 쓰고, 서버 월드의
 * 저장소는 서버가 쥔 같은 파일을 읽고 쓴다 — 전체 껍데기 jar 로더에서({@link ShimRegionStorageProbe}).
 */
@Tag("full-shells")
class RegionStorageShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void regionStorageMatchesPaperAndSharesTheServerFiles() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimRegionStorageProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

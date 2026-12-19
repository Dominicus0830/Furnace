package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 청크 필드(2026-12-19 레벨 shim 3부): ChunkAccess 의 isLightCorrect·pendingBlockEntities·postProcessing 필드를 읽고 쓰는 Paper 몸통이
 * 도는가 — 전체 껍데기 jar 로더에서({@link ShimChunkFieldsProbe}, 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class ChunkFieldsShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void chunkFieldBodiesRun() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimChunkFieldsProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

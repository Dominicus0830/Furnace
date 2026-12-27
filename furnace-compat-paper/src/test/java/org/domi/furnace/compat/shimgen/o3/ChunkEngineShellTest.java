package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Paper 청크 엔진의 작업 줄·구역 파일 차례·엔티티 묶음·상태 글({@link ShimChunkEngineProbe})과 시간 측정·틱 조각({@link ShimTickPartsProbe}), 추적 표·플러그인이 만든 빛 엔진과 엔티티 관리자({@link ShimVanillaPartsProbe}). */
@Tag("full-shells")
class ChunkEngineShellTest {

    private static void probe(Class<?> type) throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(type.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), p.getMethod("run").invoke(null));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }

    @Test
    void chunkTasksRegionIoAndEntitySlices() throws Exception { probe(ShimChunkEngineProbe.class); }

    @Test
    void timingsViewDistancesAndTickParts() throws Exception { probe(ShimTickPartsProbe.class); }

    @Test
    void trackingTableAndPluginMadeEngines() throws Exception { probe(ShimVanillaPartsProbe.class); }
}

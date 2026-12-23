package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 월드·청크의 남은 자리(2026-12-23, 설계 docs/compat/level-parts-2026-12-23.md): 청크 예약 틱·게임 이벤트 듣는 이·예약 함수·레벨 데이터·직접 만든 청크와 빛 엔진 — 전체 껍데기 jar 로더에서({@link ShimLevelRestProbe}).
 */
@Tag("full-shells")
class LevelRestShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void levelPartsReachTheServer() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimLevelRestProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

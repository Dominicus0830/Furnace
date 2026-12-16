package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 습격 보기(2026-12-16): ServerLevel 의 습격 찾기(getRaidAt·getRaids·isRaided)가 서버 습격을 같은 객체로 비추고 읽기·쓰기가 서버에 닿는가 —
 * 전체 껍데기 jar 로더에서({@link ShimRaidProbe}, 그 Paper 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class RaidShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void raidViewsMirrorServerRaids() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimRaidProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

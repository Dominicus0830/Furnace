package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 경계 레벨 필드(2026-12-17 레벨 shim 2부): 월드 경계의 CraftBukkit {@code world} 필드가 그 ServerLevel 이고, 그 필드를 읽는 Paper 경계 꾸러미 생성자가
 * 서버 경계 값으로 도는가 — 전체 껍데기 jar 로더에서({@link ShimBorderProbe}, 꾸러미 생성자 몸통은 껍데기에만 있다).
 */
@Tag("full-shells")
class BorderShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void borderPacketsReadTheLevelScale() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimBorderProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

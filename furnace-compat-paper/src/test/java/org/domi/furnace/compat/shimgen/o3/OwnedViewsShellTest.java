package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 주인(엔티티·블록 엔티티·플레이어)마다 하나인 NMS 보기는 주인의 칸에 산다 — 보기가 주인을 붙들어 전역 약한 맵에 두면 사라진 주인이 영영 남았다. 전체 껍데기 jar 로더에서({@link OwnedViewsProbe}). */
@Tag("full-shells")
class OwnedViewsShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void viewsAreSharedAndDieWithTheirOwner() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(OwnedViewsProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

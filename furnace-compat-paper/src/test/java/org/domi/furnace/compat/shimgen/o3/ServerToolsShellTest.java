package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 채팅 꾸밈 객체, 창이 기억하는 칸, 태그·등록표를 따로 읽는 도구, 측정 기록·재진입 셈·연결 대기열(2026-12-22) — 전체 껍데기 jar 로더에서({@link ShimServerToolsProbe}). */
@Tag("full-shells")
class ServerToolsShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void chatDecoratorSlotsLoadersAndQueuesWorkLikePaper() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimServerToolsProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

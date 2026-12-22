package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 네트워크 태그 묶음 손 다리(2026-12-22, ItemsAdder): {@code TagNetworkSerialization.serializeTagsToNetwork} 결과의 묶음이 서버가 클라에 보내는
 * 태그 표와 같은 바이트로 써지는가 — 전체 껍데기 jar 로더에서({@link ShimTagNetworkProbe}, {@code NetworkPayload} 는 껍데기에만 있다).
 */
@Tag("full-shells")
class TagNetworkShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void payloadsMatchTheTagsTheServerSends() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimTagNetworkProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

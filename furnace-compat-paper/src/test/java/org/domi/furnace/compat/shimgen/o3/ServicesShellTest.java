package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-18 MinecraftServer.services 정답기: Paper getSessionService·getProfileRepository·getProfileKeySignatureValidator 몸통이 서버 세션 연결·
 * 공개키로 authlib Yggdrasil 과 같은 결과(프로필 받기·텍스처 풀기·서명 확인·join·hasJoined·이름 조회)를 내는지 본다.
 */
@Tag("full-shells")
class ServicesShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void servicesUseTheServerSessionAndKeys() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(java.net.URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ServicesProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

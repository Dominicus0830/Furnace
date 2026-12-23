package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 게임에 들어가기 전(핸드셰이크·상태 조회·로그인·설정) 패킷을 패킷 라이브러리와 netty 처리기가 보고·바꾸고·버리고·넣는가. 시나리오는 {@link LoginStageProbe}. */
@Tag("full-shells")
class LoginStageShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void packetsBeforePlayPassTheLibraryAndHandlers() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(java.net.URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(LoginStageProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), (List<String>) p.getMethod("run").invoke(null));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

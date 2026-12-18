package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 12-18 MinecraftServer.packRepository 정답기: Paper getPackRepository 몸통이 서버 데이터 팩 저장소를 비추는지(목록·켜진 팩·팩 정보·켜고 끄기),
 * reloadResources 가 서버에서 다시 읽고 다시 읽기 이벤트(까닭 PLUGIN)까지 끝난 뒤 완료되는지 본다.
 */
@Tag("full-shells")
class PacksShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void packRepositoryMirrorsServerPacks() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(java.net.URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(PacksProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

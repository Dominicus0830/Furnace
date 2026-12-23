package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 층별 레지스트리·차원 종류·월드 폴더 저장소·레벨 데이터 저장 꼴·습격 목록·날씨 세기(2026-12-23, 설계 docs/compat/registries-and-storage-2026-12-23.md) —
 * 전체 껍데기 jar 로더에서({@link ShimRegistriesStorageProbe}).
 */
@Tag("full-shells")
class RegistriesStorageShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void pluginMadeValuesBehaveLikePaper() throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimRegistriesStorageProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

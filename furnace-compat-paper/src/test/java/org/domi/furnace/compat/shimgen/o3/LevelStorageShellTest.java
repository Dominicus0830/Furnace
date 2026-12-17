package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 월드 저장 손잡이·차원 타입 나머지 값(2026-12-17 레벨 shim 3부) — 전체 껍데기 jar 로더에서({@link ShimLevelStorageProbe}·{@link ShimDimensionTypeProbe}):
 * 경로 읽기는 Paper 몸통이 서버 폴더로 돌고 level.dat 쓰기는 거절되는가, 차원 타입 몬스터 설정·고정 시각·태그·효과가 바닐라 값인가.
 */
@Tag("full-shells")
class LevelStorageShellTest {

    @SuppressWarnings("unchecked")
    private static void runProbe(Class<?> probe) throws Exception {
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(probe.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run").invoke(null);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }

    @Test
    void storageAccessReadsServerFoldersAndRefusesLevelDataWrites() throws Exception { runProbe(ShimLevelStorageProbe.class); }

    @Test
    void dimensionTypeExtrasMatchVanilla() throws Exception { runProbe(ShimDimensionTypeProbe.class); }
}

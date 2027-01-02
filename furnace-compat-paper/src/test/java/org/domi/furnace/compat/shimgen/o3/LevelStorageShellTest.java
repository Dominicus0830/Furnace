package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 월드 저장 손잡이·차원 저장 데이터·차원 타입 나머지 값(2026-12-17 레벨 shim 3부) — 전체 껍데기 jar 로더에서({@link ShimLevelStorageProbe}·
 * {@link ShimDataStorageProbe}·{@link ShimDimensionTypeProbe}): 경로 읽기는 Paper 몸통이 서버 폴더로 돌고 level.dat 쓰기는 거절되는가, 플러그인 저장 데이터가
 * 서버 저장 차례에 쓰이고 서버 파일은 건드리지 않는가, 차원 타입 몬스터 설정·고정 시각·태그·효과가 바닐라 값인가.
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

    /** 플러그인 저장 데이터를 만든 서버를 닫으면(서버 저장 차례) data/<이름>.dat 이 바닐라 모양으로 남는다 — 파일은 이 로더의 NBT 읽기로 본다. */
    @Test
    void pluginSavedDataIsWrittenWithTheServerSave(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        System.setProperty(ShimDataStorageProbe.DIR, dir.toString());
        try {
            runProbe(ShimDataStorageProbe.class);
            java.nio.file.Path file = java.nio.file.Path.of(System.getProperty(ShimDataStorageProbe.DIR + ".data")).resolve("probe_counter.dat");
            assertTrue(java.nio.file.Files.isRegularFile(file), "written on the server save: " + file);
            var root = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            assertEquals(42, root.getCompoundOrEmpty("data").getIntOr("value", 0));
            assertEquals(net.minecraft.SharedConstants.WORLD_VERSION, root.getInt("DataVersion"));
            assertTrue(!java.nio.file.Files.exists(file.resolveSibling("probe_scratch.dat")), "scratch data stays in memory");
        } finally {
            System.clearProperty(ShimDataStorageProbe.DIR);
            System.clearProperty(ShimDataStorageProbe.DIR + ".data");
        }
    }

    @Test
    void dimensionTypeExtrasMatchVanilla() throws Exception { runProbe(ShimDimensionTypeProbe.class); }
}

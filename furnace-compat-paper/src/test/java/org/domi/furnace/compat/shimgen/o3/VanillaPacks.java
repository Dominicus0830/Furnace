package org.domi.furnace.compat.shimgen.o3;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;

/** 바닐라 데이터팩을 실은 시험 서버(조합법·태그를 읽는 창과 메서드용). 팩은 정답기 클래스패스의 바닐라 jar 에서 그때 푼다 — 커밋하지 않는다. */
final class VanillaPacks {
    private VanillaPacks() {}

    /** 시험 쪽: 바닐라 jar 의 data/ 를 임시 폴더에 푼다. */
    static Path unpack() throws Exception {
        Path jar = null;
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            try (ZipFile z = new ZipFile(line.trim())) {
                if (z.getEntry("data/minecraft/enchantment/sharpness.json") != null) {
                    jar = Path.of(line.trim());
                    break;
                }
            } catch (java.io.IOException notAZip) {
                // 폴더·다른 것
            }
        }
        if (jar == null) throw new IllegalStateException("no vanilla jar with the built-in data pack on the vanilla classpath");
        Path root = Files.createTempDirectory("o3-vanilla-pack");
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var it = z.entries();
            while (it.hasMoreElements()) {
                ZipEntry e = it.nextElement();
                if (e.isDirectory() || !e.getName().startsWith("data/")) continue;
                Path target = root.resolve(e.getName()).normalize();
                if (!target.startsWith(root)) throw new IllegalStateException(e.getName());
                Files.createDirectories(target.getParent());
                try (InputStream in = z.getInputStream(e)) {
                    Files.copy(in, target);
                }
            }
        }
        return root;
    }

    /** 탐침 쪽: 푼 팩을 서버에 싣는다(끝나면 닫는다). */
    static DataPackManager load(FurnaceTestServer server, String root) throws Exception {
        DataPackManager packs = DataPackManager.start(Path.of(root), Files.createTempDirectory("o3-packs-world"),
                LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        server.internals().dataPacks(packs);
        return packs;
    }
}

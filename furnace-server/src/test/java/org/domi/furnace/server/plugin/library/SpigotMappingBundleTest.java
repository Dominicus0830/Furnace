package org.domi.furnace.server.plugin.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 번들 대응표(tiny v2) → 호환 계층이 읽는 세 파일. */
class SpigotMappingBundleTest {

    @TempDir
    Path tmp;

    private static byte[] gz(String s) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (GZIPOutputStream g = new GZIPOutputStream(o)) { g.write(s.getBytes(StandardCharsets.UTF_8)); }
        return o.toByteArray();
    }

    @Test
    void convertsClassesFieldsAndMethods() throws Exception {
        String tiny = "tiny\t2\t0\tmojang+yarn\tspigot\n"
                + "c\tnet/minecraft/Util\tnet/minecraft/SystemUtils\n"
                + "\tf\t[I\tFOO\tb\n"
                + "\tm\t(Ljava/util/List;[Lnet/minecraft/Util;J)Ljava/util/Map;\tallOf\ta\n"
                + "\tm\t()V\t<init>\t<init>\n";
        var f = SpigotMappingBundle.extract(new ByteArrayInputStream(gz(tiny)), tmp.resolve("o"));
        assertEquals("net.minecraft.Util -> net.minecraft.SystemUtils:\n    int[] FOO -> b\n"
                + "    java.util.Map allOf(java.util.List,net.minecraft.Util[],long) -> a\n", Files.readString(f.mojang()));
        assertEquals("net/minecraft/SystemUtils net/minecraft/SystemUtils\n", Files.readString(f.classes()));
        assertEquals("", Files.readString(f.members()));
    }

    @Test
    void secondExtractKeepsFilesAndChangedBundleRewrites() throws Exception {
        String a = "tiny\t2\t0\tx\ty\nc\tp/A\tp/B\n";
        var f = SpigotMappingBundle.extract(new ByteArrayInputStream(gz(a)), tmp);
        long t = Files.getLastModifiedTime(f.mojang()).toMillis();
        Files.setLastModifiedTime(f.mojang(), java.nio.file.attribute.FileTime.fromMillis(t - 5000));
        SpigotMappingBundle.extract(new ByteArrayInputStream(gz(a)), tmp);
        assertEquals(t - 5000, Files.getLastModifiedTime(f.mojang()).toMillis());
        SpigotMappingBundle.extract(new ByteArrayInputStream(gz("tiny\t2\t0\tx\ty\nc\tp/A\tp/C\n")), tmp);
        assertTrue(Files.readString(f.mojang()).contains("p.C"));
    }

    @Test
    void bundledResourceIsPresentAndConverts() throws Exception {
        assertTrue(SpigotMappingBundle.present());
        try (var in = SpigotMappingBundle.open()) {
            var f = SpigotMappingBundle.extract(in, tmp);
            assertTrue(Files.size(f.mojang()) > 1_000_000);
            assertTrue(Files.readString(f.mojang()).startsWith("net.minecraft."));
            // 파일 이름만 새 판이고 내용은 옛 판인 것을 막는다(1.21.3 에 처음 생긴 클래스)
            assertTrue(Files.readString(f.mojang()).contains("net.minecraft.world.entity.monster.creaking.Creaking -> "), "names of this game version");
        }
    }
}

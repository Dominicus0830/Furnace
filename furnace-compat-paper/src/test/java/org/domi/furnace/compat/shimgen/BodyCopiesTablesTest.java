package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 몸통 복사: 만든 뒤 다른 문장이 채우는 정적 표(2026-12-22). 채우는 문장(반복문·자기 메서드 호출)도 함께 옮겨 표가 다 차 있어야 하고,
 * 채우는 문장을 못 옮기면 덜 찬 표 대신 빈 필드로 남아 읽는 메서드가 던진다.
 */
class BodyCopiesTablesTest {

    @TempDir
    Path tmp;

    static final String T = "net/minecraft/zz/Tables";

    static final String SOURCE = """
            package net.minecraft.zz;
            public class Tables {
                public static final int[] SQUARES = new int[5];
                public static final String[] NAMES = new String[2];
                public static final int[] BROKEN = new int[2];
                public static final int PICKED;
                static {
                    for (int i = 0; i < SQUARES.length; i++) SQUARES[i] = i * i;
                    fill("a", 1L);
                    BROKEN[0] = Gone.value();
                    PICKED = SQUARES[4] > 10 ? SQUARES[4] + 1 : 0;
                }
                private static void fill(String first, long tail) {
                    NAMES[0] = first;
                    NAMES[1] = first + tail;
                }
                public static int square(int i) { return SQUARES[i]; }
                public static int broken() { return BROKEN[0]; }
            }
            class Gone { static int value() { return 7; } }
            """;

    static final String TABLE = String.join("\n",
            "#furnace-sig-table\t2\tpaper-server-test",
            "C\t33\t" + T + "\tjava/lang/Object\t-\t-\t-",
            "F\t25\t" + T + "\tSQUARES\t[I\t-",
            "F\t25\t" + T + "\tNAMES\t[Ljava/lang/String;\t-",
            "F\t25\t" + T + "\tBROKEN\t[I\t-",
            "F\t25\t" + T + "\tPICKED\tI\t-",
            "M\t10\t" + T + "\tfill\t(Ljava/lang/String;J)V\t-",
            "M\t9\t" + T + "\tsquare\t(I)I\t-",
            "M\t9\t" + T + "\tbroken\t()I\t-",
            "");

    @Test
    void tablesAreCopiedWithTheStatementsThatFillThem() throws Exception {
        Path compat = tmp.resolve("compat");
        Files.createDirectories(compat);
        var empty = BodyCopiesEnumTest.table(BodyCopiesEnumTest.EMPTY);
        FullShells g = new FullShells(BodyCopiesEnumTest.table(TABLE), empty, empty, new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        BodyCopies c = BodyCopies.apply(g, out, paperJar());
        assertTrue(c.index().contains(T + ".SQUARES:[I"), c.index());
        assertFalse(c.index().contains(T + ".BROKEN:[I"), "채우는 문장이 막힌 표는 비워 둔다\n" + c.index());

        Path dir = tmp.resolve("shells");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> t = Class.forName("net.minecraft.zz.Tables", true, cl);
            assertArrayEquals(new int[] {0, 1, 4, 9, 16}, (int[]) t.getField("SQUARES").get(null));
            assertArrayEquals(new String[] {"a", "a1"}, (String[]) t.getField("NAMES").get(null));
            assertEquals(17, t.getField("PICKED").get(null));
            assertEquals(9, t.getMethod("square", int.class).invoke(null, 3));
            assertNull(t.getField("BROKEN").get(null));
            var thrown = assertThrows(InvocationTargetException.class, () -> t.getMethod("broken").invoke(null));
            assertInstanceOf(UnsupportedNmsCall.class, thrown.getCause());
        }
    }

    private Path paperJar() throws Exception {
        Path src = Files.createDirectories(tmp.resolve("src")).resolve("Tables.java"), classes = Files.createDirectories(tmp.resolve("classes"));
        Files.writeString(src, SOURCE);
        assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "21", "-XDstringConcat=inline", "-proc:none",
                "-d", classes.toString(), src.toString()));
        Path jar = tmp.resolve("paper.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (String n : List.of("Tables", "Gone")) {
                z.putNextEntry(new ZipEntry("net/minecraft/zz/" + n + ".class"));
                z.write(Files.readAllBytes(classes.resolve("net/minecraft/zz/" + n + ".class")));
                z.closeEntry();
            }
        }
        return jar;
    }
}

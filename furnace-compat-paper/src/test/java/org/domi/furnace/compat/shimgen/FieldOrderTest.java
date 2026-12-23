package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

/** 리플렉션으로 "이 형식의 몇째 필드"를 고르는 플러그인을 위해 껍데기 필드를 Paper 선언 순서로 늘어놓는다. */
class FieldOrderTest {

    @TempDir
    Path tmp;

    private static byte[] type(String name, List<String> components, String... fields) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL, name, null, components.isEmpty() ? "java/lang/Object" : "java/lang/Record", null);
        for (String c : components) cw.visitRecordComponent(c, "Ljava/util/Optional;", null).visitEnd();
        for (String f : fields) cw.visitField(Opcodes.ACC_PRIVATE, f, "Ljava/util/Optional;", null, null).visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static List<String> order(byte[] type) {
        ClassNode cn = new ClassNode();
        new ClassReader(type).accept(cn, 0);
        List<String> out = new ArrayList<>();
        cn.fields.forEach(f -> out.add(f.name));
        return out;
    }

    @Test
    void fieldsFollowThePaperJarAndUnknownOnesStayLast() throws Exception {
        Path jar = tmp.resolve("paper.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            z.putNextEntry(new ZipEntry("a/Status.class"));
            z.write(type("a/Status", List.of(), "players", "version", "favicon"));
            z.closeEntry();
        }
        byte[] same = type("a/Other", List.of(), "b", "a");
        Map<String, byte[]> classes = new TreeMap<>(Map.of("a/Status", type("a/Status", List.of(), "added", "favicon", "own", "players", "version"), "a/Other", same));
        FieldOrder.apply(classes, jar.toString());
        assertEquals(List.of("players", "version", "favicon", "added", "own"), order(classes.get("a/Status")));
        assertSame(same, classes.get("a/Other"), "Paper 에 없는 클래스는 그대로");
    }

    @Test
    void recordsFollowTheirComponentsWithoutThePaperJar() throws Exception {
        Map<String, byte[]> classes = new TreeMap<>(Map.of("a/Status", type("a/Status", List.of("players", "version", "favicon"), "CODEC", "favicon", "players", "version")));
        FieldOrder.apply(classes, "");
        assertEquals(List.of("players", "version", "favicon", "CODEC"), order(classes.get("a/Status")));
    }
}

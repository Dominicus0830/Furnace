package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.RecordComponentVisitor;
import org.objectweb.asm.tree.ClassNode;

/**
 * 필드 선언 순서(2026-12-23). 서명표는 멤버를 이름 순서로 적으므로 껍데기의 필드도 이름 순서가 되는데, 리플렉션으로 "이 형식의 몇째 필드"를 고르는
 * 플러그인(ProtocolLib 의 서버 목록 응답 등)은 Paper 의 선언 순서를 믿는다. 다 만든 클래스의 필드를 Paper 서버 jar 의 순서로 다시 늘어놓는다.
 * jar 가 없으면(jar 없이 도는 빌드) 레코드만 구성 요소 순서로. Paper 에 없는 필드는 뒤에 원래 순서대로 남는다.
 */
final class FieldOrder {

    private FieldOrder() {}

    static String apply(Map<String, byte[]> classes, String paperJar) throws IOException {
        int changed = 0;
        try (ZipFile paper = paperJar.isEmpty() || !Files.isRegularFile(Path.of(paperJar)) ? null : new ZipFile(paperJar)) {
            for (Map.Entry<String, byte[]> e : classes.entrySet()) {
                List<String> now = new ArrayList<>(), components = new ArrayList<>(), want = new ArrayList<>();
                fields(e.getValue(), now, components);
                if (now.size() < 2) continue;
                var entry = paper == null ? null : paper.getEntry(e.getKey() + ".class");
                if (entry == null) want = components;
                else {
                    try (InputStream in = paper.getInputStream(entry)) {
                        fields(in.readAllBytes(), want, new ArrayList<>());
                    }
                }
                Map<String, Integer> at = new HashMap<>();
                for (String f : want) at.putIfAbsent(f, at.size());
                Comparator<String> order = Comparator.comparingInt(f -> at.getOrDefault(f, Integer.MAX_VALUE));
                if (now.stream().sorted(order).toList().equals(now)) continue;
                ClassNode cn = new ClassNode();
                new ClassReader(e.getValue()).accept(cn, 0);
                cn.fields.sort(Comparator.comparing(f -> f.name, order));
                ClassWriter cw = new ClassWriter(0);
                cn.accept(cw);
                e.setValue(cw.toByteArray());
                changed++;
            }
        }
        return "field order of " + changed + " classes follows the Paper declarations";
    }

    private static void fields(byte[] bytes, List<String> fields, List<String> components) {
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                fields.add(name);
                return null;
            }

            @Override
            public RecordComponentVisitor visitRecordComponent(String name, String desc, String sig) {
                components.add(name);
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }
}

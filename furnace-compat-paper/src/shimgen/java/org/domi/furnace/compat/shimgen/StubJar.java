package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;

/**
 * 첫 기동 생성기가 "이미 있는 클래스"로만 보는 서버 제공 라이브러리를 선언만 남긴 jar 하나로 만든다(메서드 몸통·디버그 정보 없음).
 * 그러면 생성 때 라이브러리를 따로 받지 않아도 된다. 인자: {@code <결과 jar> <라이브러리 jar...>}. 같은 이름은 앞 jar 가 이긴다.
 */
public final class StubJar {
    private StubJar() {}

    public static void main(String[] args) throws IOException {
        Map<String, byte[]> out = new TreeMap<>();
        for (int i = 1; i < args.length; i++) {
            try (ZipFile z = new ZipFile(args[i])) {
                for (var en = z.entries(); en.hasMoreElements(); ) {
                    var e = en.nextElement();
                    String n = e.getName();
                    if (!n.endsWith(".class") || n.startsWith("META-INF/") || n.endsWith("module-info.class") || out.containsKey(n)) continue;
                    ClassWriter w = new ClassWriter(0);
                    new ClassReader(z.getInputStream(e).readAllBytes()).accept(w, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    out.put(n, w.toByteArray());
                }
            }
        }
        Path target = Path.of(args[0]);
        Files.createDirectories(target.toAbsolutePath().getParent());
        try (OutputStream os = Files.newOutputStream(target); JarOutputStream j = new JarOutputStream(os)) {
            for (var e : out.entrySet()) {
                JarEntry je = new JarEntry(e.getKey());
                je.setTime(0);
                j.putNextEntry(je);
                j.write(e.getValue());
                j.closeEntry();
            }
        }
    }
}

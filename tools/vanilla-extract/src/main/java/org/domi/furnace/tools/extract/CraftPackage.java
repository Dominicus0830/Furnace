package org.domi.furnace.tools.extract;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Paper 1.20.4 까지의 서버 jar 는 CraftBukkit 을 {@code org/bukkit/craftbukkit/v1_20_R1/} 처럼 판 이름이 붙은 폴더에 둔다. 이 서버의 호환 클래스와
 * 껍데기는 판과 무관하게 접미사 없는 이름을 쓰므로(플러그인이 읽는 이름은 {@code CraftNames} 가 붙인다), 서명표·몸통 복사가 읽는 jar 를 접미사 없는 이름으로
 * 고쳐 쓴다. 개발 도구와 첫 기동({@code RuntimeShells})이 같은 코드를 쓴다.
 */
public final class CraftPackage {
    private static final Pattern VERSIONED = Pattern.compile("(org[/.]bukkit[/.]craftbukkit)[/.]v\\d+_\\d+_R\\d+(?=[/.]|$)");
    private static final Pattern ENTRY = Pattern.compile("org/bukkit/craftbukkit/v\\d+_\\d+_R\\d+/.*");

    private CraftPackage() {}

    static String plain(String name) {
        Matcher m = VERSIONED.matcher(name);
        return m.find() ? m.replaceAll("$1") : name;
    }

    private static final Remapper REMAPPER = new Remapper() {
        @Override
        public String map(String internalName) { return plain(internalName); }

        @Override
        public Object mapValue(Object value) { return value instanceof String s ? plain(s) : super.mapValue(value); }
    };

    /** 접미사가 붙은 클래스가 하나도 없으면(1.20.5 부터) 파일을 건드리지 않는다. */
    public static boolean strip(Path jar) throws IOException {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            if (z.stream().noneMatch(e -> ENTRY.matcher(e.getName()).matches())) return false;
            Path tmp = jar.resolveSibling(jar.getFileName() + ".plain");
            Set<String> seen = new HashSet<>();
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(tmp))) {
                out.setLevel(1);
                for (var en = z.entries(); en.hasMoreElements(); ) {
                    ZipEntry e = en.nextElement();
                    if (e.isDirectory()) continue;
                    String name = plain(e.getName());
                    if (!seen.add(name)) throw new IOException("접미사를 떼면 겹치는 항목: " + name);
                    byte[] body = z.getInputStream(e).readAllBytes();
                    if (name.endsWith(".class") && new String(body, StandardCharsets.ISO_8859_1).contains("craftbukkit")) {
                        ClassWriter w = new ClassWriter(0);
                        new ClassReader(body).accept(new ClassRemapper(w, REMAPPER), 0);
                        body = w.toByteArray();
                    }
                    ZipEntry to = new ZipEntry(name);
                    to.setTime(e.getTime());
                    out.putNextEntry(to);
                    out.write(body);
                    out.closeEntry();
                }
            }
            Files.move(tmp, jar, StandardCopyOption.REPLACE_EXISTING);
        }
        System.out.println("[craft 패키지] 판 접미사를 뗐다 → " + jar);
        return true;
    }
}

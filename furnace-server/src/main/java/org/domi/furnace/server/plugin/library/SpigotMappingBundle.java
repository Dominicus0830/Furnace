// jar 에 실린 Spigot 이름 대응표(tiny v2: Mojang 이름 → Spigot 이름)를 호환 계층이 읽는 세 파일(server.txt·cl.csrg·members.csrg)로 풀어 캐시에 둔다.
// 자료 출처와 라이선스 판단은 docs/policy/licensing.md "Spigot 이름 대응표" 항, 다시 만드는 법은 tools/compat/gen-spigot-names.md.
// 세 파일의 뜻: "난독화" 칸을 Spigot 이름으로 쓴다 — server.txt 는 Mojang 이름 → Spigot 이름(멤버 포함), cl.csrg 는 Spigot 클래스끼리 같은 이름,
// members.csrg 는 비어 있다(Spigot 이 붙인 멤버 이름이 이미 server.txt 에 들어 있다). 호환 계층의 SpigotMappings 가 그대로 읽는다.
package org.domi.furnace.server.plugin.library;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.GZIPInputStream;

public final class SpigotMappingBundle {

    /** 서버 jar 안의 자원 경로. */
    public static final String RESOURCE = "/furnace-mappings/spigot-names-" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".tiny.gz";
    static final String STAMP = "bundled.sha256";

    private SpigotMappingBundle() {}

    /** 자원이 이 jar 에 있는가. */
    public static boolean present() {
        return SpigotMappingBundle.class.getResource(RESOURCE) != null;
    }

    /** 자원을 연다(없으면 null). */
    public static InputStream open() {
        return SpigotMappingBundle.class.getResourceAsStream(RESOURCE);
    }

    /**
     * 번들을 {@code dir} 에 세 파일로 푼다. 이미 같은 번들로 푼 파일이 있으면 다시 쓰지 않는다.
     * @return 풀린 세 파일(Mojang server.txt, 클래스 csrg, 멤버 csrg)
     */
    public static SpigotMappingFiles.Files3 extract(InputStream bundle, Path dir) throws IOException {
        byte[] raw = bundle.readAllBytes();
        String sha;
        try {
            sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        Path server = dir.resolve("server.txt");
        Path classes = dir.resolve("cl.csrg");
        Path members = dir.resolve("members.csrg");
        Path stamp = dir.resolve(STAMP);
        if (Files.isRegularFile(server) && Files.isRegularFile(classes) && Files.isRegularFile(members) && Files.isRegularFile(stamp)
                && sha.equals(Files.readString(stamp, StandardCharsets.UTF_8).strip())) {
            return new SpigotMappingFiles.Files3(server, classes, members);
        }
        Files.createDirectories(dir);
        StringBuilder proguard = new StringBuilder(8 << 20);
        StringBuilder cl = new StringBuilder(256 << 10);
        convert(new java.io.ByteArrayInputStream(raw), proguard, cl);
        write(server, proguard.toString());
        write(classes, cl.toString());
        write(members, "");
        write(stamp, sha + "\n");   // 마지막에 쓴다 — 중간에 끊기면 다음에 다시 푼다
        return new SpigotMappingFiles.Files3(server, classes, members);
    }

    private static void write(Path p, String text) throws IOException {
        Path tmp = Files.createTempFile(p.getParent(), "bundle-", ".tmp");
        try {
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** tiny v2(gzip) → ProGuard 글(Mojang → Spigot)과 클래스 csrg 글. */
    static void convert(InputStream gzTiny, StringBuilder proguard, StringBuilder csrg) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(gzTiny), StandardCharsets.UTF_8))) {
            String header = in.readLine();
            if (header == null || !header.startsWith("tiny\t2\t")) throw new IOException("not a tiny v2 mapping");
            String line;
            boolean inClass = false;
            List<String> pending = new ArrayList<>();
            while ((line = in.readLine()) != null) {
                if (line.startsWith("c\t")) {
                    String[] t = line.split("\t");
                    if (t.length < 3) { inClass = false; continue; }
                    proguard.append(t[1].replace('/', '.')).append(" -> ").append(t[2].replace('/', '.')).append(":\n");
                    csrg.append(t[2]).append(' ').append(t[2]).append('\n');
                    inClass = true;
                } else if (inClass && line.startsWith("\t") && line.length() > 2 && line.charAt(2) == '\t') {
                    String[] t = line.substring(1).split("\t");   // kind, desc, left, right
                    if (t.length < 3) continue;
                    String name = t[2];
                    String obf = t.length > 3 && !t[3].isEmpty() ? t[3] : name;
                    if (t[0].equals("f")) {
                        proguard.append("    ").append(javaType(t[1], 0, new int[1])).append(' ').append(name).append(" -> ").append(obf).append('\n');
                    } else if (t[0].equals("m") && !name.startsWith("<")) {
                        proguard.append("    ").append(methodSig(t[1], name)).append(" -> ").append(obf).append('\n');
                    }
                }
            }
        }
    }

    private static String methodSig(String desc, String name) {
        int[] pos = new int[1];
        StringBuilder args = new StringBuilder();
        int i = 1;   // '(' 다음
        while (desc.charAt(i) != ')') {
            if (args.length() > 0) args.append(',');
            args.append(javaType(desc, i, pos));
            i = pos[0];
        }
        String ret = javaType(desc, i + 1, pos);
        return ret + " " + name + "(" + args + ")";
    }

    /** {@code desc} 의 {@code from} 위치 서술자 하나를 자바 형 이름으로 바꾸고 다음 위치를 {@code next[0]} 에 둔다. */
    private static String javaType(String desc, int from, int[] next) {
        int i = from;
        int dims = 0;
        while (desc.charAt(i) == '[') { dims++; i++; }
        String base;
        char c = desc.charAt(i);
        switch (c) {
            case 'V' -> { base = "void"; i++; }
            case 'Z' -> { base = "boolean"; i++; }
            case 'B' -> { base = "byte"; i++; }
            case 'C' -> { base = "char"; i++; }
            case 'S' -> { base = "short"; i++; }
            case 'I' -> { base = "int"; i++; }
            case 'J' -> { base = "long"; i++; }
            case 'F' -> { base = "float"; i++; }
            case 'D' -> { base = "double"; i++; }
            case 'L' -> {
                int semi = desc.indexOf(';', i);
                base = desc.substring(i + 1, semi).replace('/', '.');
                i = semi + 1;
            }
            default -> throw new IllegalArgumentException("bad descriptor: " + desc);
        }
        next[0] = i;
        return base + "[]".repeat(dims);
    }
}

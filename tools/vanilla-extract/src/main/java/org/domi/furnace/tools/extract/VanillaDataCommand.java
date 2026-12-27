package org.domi.furnace.tools.extract;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * 바닐라 서버 jar 안의 데이터 파일({@code data/}·{@code assets/}·{@code version.json})을 폴더 하나에 푼다.
 * 시험과 개발 실행이 읽는 파일이라 저장소에 두지 않고 빌드가 필요할 때 만든다(Mojang 파일은 커밋하지 않는다).
 */
final class VanillaDataCommand {
    /** 푸는 범위를 바꾸면 올린다. */
    private static final String FORMAT = "1";

    private VanillaDataCommand() {}

    static boolean run(Options o) throws IOException {
        Path bundler = new Preparer(o).bundler();
        Path out = o.out.toAbsolutePath().normalize();
        Path stamp = out.resolve(".stamp");
        String want = FORMAT + "|" + Downloader.sha1(bundler);
        if (Files.isRegularFile(stamp) && Files.readString(stamp).equals(want)) return true;
        if (Files.isDirectory(out) && !Files.isRegularFile(stamp)) {
            try (var s = Files.list(out)) {
                if (s.findAny().isPresent()) throw new IOException("이 도구가 만든 폴더가 아니라 지우지 않는다: " + out);
            }
        }
        Preparer.deleteTree(out);
        Files.createDirectories(out);
        int files = 0;
        try (ZipFile zip = new ZipFile(bundler.toFile())) {
            String list = new String(zip.getInputStream(zip.getEntry("META-INF/versions.list")).readAllBytes(), StandardCharsets.UTF_8);
            ZipEntry inner = zip.getEntry("META-INF/versions/" + list.trim().split("\n")[0].split("\t")[2]);
            try (ZipInputStream in = new ZipInputStream(zip.getInputStream(inner))) {
                for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                    String n = e.getName();
                    if (e.isDirectory() || !(n.startsWith("data/") || n.startsWith("assets/") || n.equals("version.json"))) continue;
                    Path to = out.resolve(n).normalize();
                    if (!to.startsWith(out)) throw new IOException("폴더 밖을 가리키는 항목: " + n);
                    Files.createDirectories(to.getParent());
                    Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
                    files++;
                }
            }
        }
        Files.writeString(stamp, want);
        System.out.println("[바닐라 데이터] " + o.mc + ": 파일 " + files + "개 → " + out);
        return files > 0;
    }
}

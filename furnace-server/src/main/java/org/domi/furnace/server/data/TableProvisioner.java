// 첫 기동 때 블록·아이템·엔티티·레지스트리 표를 만든다. 배포 jar 에는 표 대신 만드는 도구와 미리 컴파일한 추출기(META-INF/furnace/tablegen/)만
// 싣는다. 도구는 공식 주소에서 대응표를 받아 바닐라 서버 jar 의 이름을 풀고 따로 된 JVM 에서 돈다. 결과 폴더 이름은 실린 도구의 sha256 이라
// 판이 바뀌면 새로 만들고, 임시 폴더에 다 쓴 뒤 옮기므로 있는 폴더는 늘 다 만든 것이다. 인터넷이 없는 서버는 cache 폴더를 복사해 오면 된다.
package org.domi.furnace.server.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TableProvisioner {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    static final String DIR = "META-INF/furnace/tablegen/";
    static final String MAIN = "org.domi.furnace.tools.extract.TableGen";

    private TableProvisioner() {}

    /** 표를 실은 빌드(개발 실행·시험)면 아무것도 하지 않는다. 아니면 만들어 두고 {@link BuiltinResources} 에 알린다. */
    public static void ensure(Path serverDir) throws IOException {
        ensure(TableProvisioner.class.getClassLoader(), serverDir);
    }

    static void ensure(ClassLoader source, Path serverDir) throws IOException {
        if (source.getResource(DIR + "index.txt") == null) return;
        List<String> names = index(source);
        MessageDigest md = sha256();
        for (String n : names) {
            md.update(n.getBytes(StandardCharsets.UTF_8));
            md.update(read(source, n));
        }
        Path cache = serverDir.toAbsolutePath().normalize().resolve("cache");
        Path out = cache.resolve("tables-" + VanillaData.VERSION + "-" + HexFormat.of().formatHex(md.digest()).substring(0, 16));
        if (!Files.isDirectory(out)) build(source, names, serverDir, cache, out);
        BuiltinResources.installTables(out);
    }

    private static void build(ClassLoader source, List<String> names, Path serverDir, Path cache, Path out) throws IOException {
        log.info(Lang.t("data.tables-start"));
        long start = System.nanoTime();
        Path work = cache.resolve("tablegen-work");
        Path logFile = cache.resolve("tablegen.log");
        Files.createDirectories(cache);
        delete(work);   // 앞 시도가 중간에 꺼졌으면 남은 것을 버린다
        try {
            List<String> classpath = new ArrayList<>();
            for (String n : names) {
                Path target = work.resolve("bundle").resolve(n);
                Files.createDirectories(target.getParent());
                Files.write(target, read(source, n));
                if (n.startsWith("lib/")) classpath.add(target.toString());
            }
            List<String> cmd = new ArrayList<>();
            cmd.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
            cmd.add("-Xmx2g");
            // 프록시 설정은 그대로 넘긴다
            for (String key : System.getProperties().stringPropertyNames()) {
                if (key.startsWith("http.") || key.startsWith("https.") || key.startsWith("javax.net.ssl.")) {
                    cmd.add("-D" + key + "=" + System.getProperty(key));
                }
            }
            cmd.add("-cp");
            cmd.add(String.join(java.io.File.pathSeparator, classpath));
            cmd.add(MAIN);
            cmd.add(work.resolve("run").toString());
            cmd.add(VanillaData.expectedJar(serverDir).toString());
            cmd.add(work.resolve("bundle/exporters").toString());
            cmd.add(work.resolve("tables").toString());
            cmd.add(VanillaData.VERSION);
            int exit = run(cmd, logFile);
            if (exit != 0 || !Files.isDirectory(work.resolve("tables"))) throw new IOException("exit " + exit);
            Files.move(work.resolve("tables"), out, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new IOException(Lang.t("data.tables-failed", e.getMessage(), logFile), e);
        } finally {
            delete(work);
        }
        removeOldVersions(cache, out);
        log.info(Lang.t("data.tables-done", String.valueOf((System.nanoTime() - start) / 1_000_000_000L)));
    }

    private static int run(List<String> cmd, Path logFile) throws IOException {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try (var in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
             var out = new PrintWriter(Files.newBufferedWriter(logFile, StandardCharsets.UTF_8), true)) {
            for (String line; (line = in.readLine()) != null; ) out.println(line);
            return p.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } finally {
            p.destroyForcibly();
        }
    }

    private static List<String> index(ClassLoader source) throws IOException {
        List<String> out = new ArrayList<>();
        try (InputStream in = source.getResourceAsStream(DIR + "index.txt")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                String n = line.trim();
                if (n.isEmpty()) continue;
                if (n.startsWith("/") || n.contains("\\") || n.contains("..")) throw new IOException("suspicious generator file name: " + n);
                out.add(n);
            }
        }
        return out;
    }

    private static byte[] read(ClassLoader source, String name) throws IOException {
        try (InputStream in = source.getResourceAsStream(DIR + name)) {
            if (in == null) throw new IOException("generator file is missing: " + name);
            return in.readAllBytes();
        }
    }

    private static void removeOldVersions(Path cache, Path keep) {
        try (var files = Files.list(cache)) {
            for (Path p : files.toList()) {
                if (!p.equals(keep) && p.getFileName().toString().matches("tables-.*-[0-9a-f]{16}")) delete(p);
            }
        } catch (IOException ignored) {
            // 정리만 건너뛴다
        }
    }

    private static void delete(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

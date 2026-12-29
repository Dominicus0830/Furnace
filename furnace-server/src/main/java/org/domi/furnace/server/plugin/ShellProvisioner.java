// 첫 기동 때 전체 껍데기 jar(furnace-compat-shells.jar)를 만든다. 배포 jar 에는 Mojang 코드가 섞인 껍데기를 싣지 않고, 생성기와 그 입력
// (META-INF/furnace/shellgen/)만 싣는다. 생성기(furnace-shimgen.jar 의 Main-Class)는 공식 주소에서 원본을 받아 따로 된 JVM 에서 돈다.
// 결과 이름은 입력(생성기·입력·호환 jar)의 sha256 이라 판이 바뀌면 새로 만들고, 생성기가 임시 파일에 쓴 뒤 옮기므로 있는 파일은 늘 다 만든 것이다.
// 그래서 인터넷이 없는 서버는 다른 서버의 라이브러리 캐시(기본 plugins/.libraries/compat)를 복사해 와도 된다.
package org.domi.furnace.server.plugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import org.domi.furnace.server.data.VanillaData;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ShellProvisioner {

    private static final Logger log = LoggerFactory.getLogger(ShellProvisioner.class);
    /** 실린 생성기 파일 목록(한 줄에 하나). 이 자원이 있으면 껍데기 jar 를 만들 수 있다. */
    static final String DIR = "META-INF/furnace/shellgen/";
    static final String INDEX = DIR + "index.txt";

    /** 같은 JVM 안에서 겹치지 않게(파일 잠금은 프로세스 사이만 막는다). */
    private static final Object GENERATING = new Object();

    private final ClassLoader source;
    private final Path serverDir;

    ShellProvisioner(ClassLoader source, Path serverDir) {
        this.source = source;
        this.serverDir = serverDir;
    }

    boolean available() { return source.getResource(INDEX) != null; }

    /**
     * 껍데기 jar 를 돌려준다. 없으면 만든다.
     */
    Path provide(Path dir, Path compatModule) throws IOException {
        List<String> names = index();
        MessageDigest md = sha256();
        for (String n : names) {
            md.update(n.getBytes(StandardCharsets.UTF_8));
            md.update(read(n));
        }
        md.update(Files.readAllBytes(compatModule));
        Path out = dir.resolve("furnace-compat-shells-" + HexFormat.of().formatHex(md.digest()).substring(0, 16) + ".jar");
        if (Files.isRegularFile(out)) return out;

        // 라이브러리 캐시를 같이 쓰는 서버들이 처음 함께 켜지면 작업 폴더가 겹친다: 하나가 만들고 나머지는 기다렸다 그 결과를 쓴다
        synchronized (GENERATING) {
            try (FileChannel channel = FileChannel.open(dir.resolve("shellgen.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
                if (channel.tryLock() == null) {
                    log.info(Lang.t("plugin.shells-wait", dir.toAbsolutePath()));
                    channel.lock();   // 채널이 닫힐 때 풀린다
                }
                if (!Files.isRegularFile(out)) generate(dir, compatModule, names, out);
                return out;
            }
        }
    }

    private void generate(Path dir, Path compatModule, List<String> names, Path out) throws IOException {
        log.info(Lang.t("plugin.shells-start"));
        long start = System.nanoTime();
        Path work = dir.resolve("shellgen-work");
        delete(work);   // 앞 시도가 중간에 꺼졌으면 남은 것을 버린다
        Path logFile = dir.resolve("shellgen.log");
        try {
            List<String> classpath = new ArrayList<>();
            String main = null;
            for (String n : names) {
                Path target = work.resolve("bundle").resolve(n);
                Files.createDirectories(target.getParent());
                Files.write(target, read(n));
                if (n.startsWith("lib/")) {
                    classpath.add(target.toString());
                    if (main == null) main = mainClass(target);
                }
            }
            if (main == null) throw new IOException("no generator main class in " + DIR);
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
            cmd.add(main);
            cmd.add(work.resolve("run").toString());
            cmd.add(VanillaData.expectedJar(serverDir).toAbsolutePath().toString());
            cmd.add(work.resolve("bundle/inputs").toString());
            cmd.add(compatModule.toString());
            cmd.add(out.toString());
            int exit = run(cmd, logFile);
            if (exit != 0 || !Files.isRegularFile(out)) throw new IOException("exit " + exit);
        } catch (IOException e) {
            throw new IOException(Lang.t("plugin.shells-failed", e.getMessage(), logFile.toAbsolutePath(), dir), e);
        } finally {
            delete(work);
        }
        removeOldVersions(dir, out);
        log.info(Lang.t("plugin.shells-done", String.valueOf((System.nanoTime() - start) / 1_000_000_000L)));
    }

    /** jar 의 Main-Class, 없으면 null. */
    private static String mainClass(Path jar) {
        try (var j = new java.util.jar.JarFile(jar.toFile())) {
            var m = j.getManifest();
            return m == null ? null : m.getMainAttributes().getValue(java.util.jar.Attributes.Name.MAIN_CLASS);
        } catch (IOException e) {
            return null;   // jar 가 아닌 파일(라이브러리가 아니다)
        }
    }

    private static int run(List<String> cmd, Path logFile) throws IOException {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try (var in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
             var out = new PrintWriter(Files.newBufferedWriter(logFile, StandardCharsets.UTF_8), true)) {
            for (String line; (line = in.readLine()) != null; ) {
                out.println(line);
                int at = line.indexOf("[shells] ");
                if (at >= 0) log.info("{}", line.substring(at));
            }
            return p.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } finally {
            p.destroyForcibly();
        }
    }

    private List<String> index() throws IOException {
        List<String> out = new ArrayList<>();
        try (InputStream in = source.getResourceAsStream(INDEX)) {
            if (in == null) throw new IOException("shell generator is not in this server jar");
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                String n = line.trim();
                if (n.isEmpty()) continue;
                if (n.startsWith("/") || n.contains("\\") || n.contains("..")) throw new IOException("suspicious generator file name: " + n);
                out.add(n);
            }
        }
        return out;
    }

    private byte[] read(String name) throws IOException {
        try (InputStream in = source.getResourceAsStream(DIR + name)) {
            if (in == null) throw new IOException("generator file is missing: " + name);
            return in.readAllBytes();
        }
    }

    private static void removeOldVersions(Path dir, Path keep) {
        try (var files = Files.list(dir)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String n = p.getFileName().toString();
                if (!p.equals(keep) && n.matches("furnace-compat-shells-[0-9a-f]{16}\\.jar")) Files.deleteIfExists(p);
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

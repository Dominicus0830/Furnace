package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.domi.furnace.tools.extract.Main;

/**
 * 첫 기동 때 {@code furnace-compat-shells.jar} 를 만든다. 배포 파일에는 Mojang 코드가 섞인 껍데기를 싣지 않고, 공식 주소에서 원본을 받아
 * 빌드와 같은 생성기({@link FullShells})를 돌린다. 서버가 따로 된 JVM 으로 띄운다(메모리를 다 돌려주고, 중간에 죽어도 서버는 산다).
 *
 * <p>인자: {@code <작업 폴더> <Mojang 서버 jar> <입력 폴더> <호환 jar> <결과 jar>}.
 * 입력 폴더는 빌드가 실은 지문·연결 줄·칸 번호표·라이브러리 선언 jar 다. 결과는 임시 파일에 쓰고 마지막에 옮기므로 반쯤 만든 jar 가 남지 않는다.
 */
public final class RuntimeShells {
    static final String MC = "1.21.10";
    // 빌드의 서명표를 만든 Paper 와 같은 판(지문이 다르면 생성기가 멈춘다)
    private static final String PAPERCLIP_SHA256 = "158703f75a26f842ea656b3dc6d75bf3d1ec176b97a2c36384d0b80b3871af53";
    private static final String PAPERCLIP_URL = "https://fill-data.papermc.io/v1/objects/" + PAPERCLIP_SHA256 + "/paper-" + MC + "-130.jar";

    private RuntimeShells() {}

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]).toAbsolutePath();
        Path mojang = Path.of(args[1]).toAbsolutePath();
        Path inputs = Path.of(args[2]).toAbsolutePath();
        Path compat = Path.of(args[3]).toAbsolutePath();
        Path out = Path.of(args[4]).toAbsolutePath();
        Files.createDirectories(work);

        System.out.println("[shells] 1/4 downloading Paper " + MC);
        Files.createDirectories(out.getParent());
        Path paper = paperServer(work, mojang, out.getParent());

        System.out.println("[shells] 2/4 reading signatures");
        Path cache = work.resolve("cache");
        Path dir = cache.resolve(MC);
        Files.createDirectories(dir);
        Files.copy(mojang, dir.resolve("server.jar"), StandardCopyOption.REPLACE_EXISTING);
        String[] base = {"--mc", MC, "--cache", cache.toString(), "--repo", work.toString()};
        extract(base, "--mode", "sig-table");
        extract(base, "--mode", "sig-table", "--sig-paper-api");
        extract(base, "--mode", "sig-table", "--sig-jar", paper.toString(), "--sig-name", "paper-server",
                "--sig-prefix", "net/minecraft/,com/mojang/,org/bukkit/,io/papermc/,com/destroystokyo/,ca/spottedleaf/,alternate/current/");
        extract(base, "--mode", "fill-table", "--sig-jar", paper.toString(), "--sig-name", "paper", "--sig-prefix", "net/minecraft/,com/mojang/");
        extract(base, "--mode", "fill-table");

        System.out.println("[shells] 3/4 generating classes");
        Path compatClasses = work.resolve("compat-classes");
        unzip(compat, compatClasses);
        Path classes = work.resolve("classes");
        System.setProperty(BodyCopies.PAPER_JAR_PROP, paper.toString());
        System.setProperty(BodyCopies.VANILLA_JAR_PROP, dir.resolve(MC.startsWith("1.") ? "work/server-mojmap.jar" : "work/server-inner.jar").toString());
        FullShells.main(new String[] {
                classes.toString(), work.resolve("report.md").toString(), inputs.resolve("full-shells.fp").toString(), "false",
                compatClasses + java.io.File.pathSeparator + inputs.resolve("existing-stubs.jar"),
                dir.resolve("sig-table-paper-server.tsv.gz").toString(), dir.resolve("sig-table.tsv.gz").toString(),
                dir.resolve("sig-table-paper-api.tsv.gz").toString(), dir.resolve("work/libs").toString(),
                dir.resolve("fill-table.tsv.gz").toString(), "-", "-", "false",
                dir.resolve("fill-table-paper.tsv.gz").toString(), inputs.resolve("fill-tables.fp").toString(),
                compatClasses.toString(),
                inputs.resolve("links") + java.io.File.pathSeparator + inputs.resolve("ports-links"),
                inputs.resolve("data-slots.txt").toString()});

        System.out.println("[shells] 4/4 writing " + out.getFileName());
        Files.createDirectories(out.getParent());
        Path tmp = Files.createTempFile(out.getParent(), "shells", ".tmp");
        jar(classes, tmp);
        Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void extract(String[] base, String... more) throws IOException {
        List<String> a = new ArrayList<>(List.of(base));
        a.addAll(List.of(more));
        Main.execute(a.toArray(String[]::new));
    }

    /** 공식 paperclip 을 받아(sha256 확인) 그 패치 모드로 Mojang 서버 jar 에서 Paper 서버 jar 를 만든다. */
    private static Path paperServer(Path work, Path mojang, Path keep) throws IOException, InterruptedException {
        // 호환 폴더에 남겨 둔다: 서버를 새 판으로 바꿔 다시 만들 때 인터넷이 없어도 된다
        Path kept = keep.resolve("paperclip-" + PAPERCLIP_SHA256.substring(0, 16) + ".jar");
        if (!Files.isRegularFile(kept) || !sha256(kept).equals(PAPERCLIP_SHA256)) {
            Path tmp = work.resolve("paperclip.jar.tmp");
            download(tmp);
            Files.move(tmp, kept, StandardCopyOption.REPLACE_EXISTING);
        }
        Path clip = work.resolve("paperclip.jar");
        Files.copy(kept, clip, StandardCopyOption.REPLACE_EXISTING);
        Path clipCache = work.resolve("cache/mojang_" + MC + ".jar");
        Files.createDirectories(clipCache.getParent());
        Files.copy(mojang, clipCache, StandardCopyOption.REPLACE_EXISTING);
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Dpaperclip.patchonly=true",
                "-jar", clip.toString()).directory(work.toFile()).inheritIO().start();
        if (p.waitFor() != 0) throw new IOException("Paper patching failed (exit " + p.exitValue() + ")");
        Path server = work.resolve("versions/" + MC + "/paper-" + MC + ".jar");
        addServerLibraries(server, work.resolve("libraries"));
        return server;
    }

    /**
     * Paper 가 서버 jar 에서 떼어 낸 라이브러리 가운데 서버 클래스의 선언이 가리키는 것(1.21.4 부터 concurrentutil)을 서버 jar 에 합친다 — 서명표와
     * 몸통 복사는 서버 jar 하나만 읽는다. 클라우드·러너의 표는 {@code tools/cloud/merge-server-libs.py} 가 같은 일을 한다.
     */
    private static void addServerLibraries(Path server, Path libraries) throws IOException {
        Path root = libraries.resolve("ca/spottedleaf/concurrentutil");
        List<Path> jars;
        try (Stream<Path> s = Files.walk(root)) {
            jars = s.filter(f -> f.toString().endsWith(".jar")).toList();
        }
        if (jars.size() != 1) throw new IOException("expected one concurrentutil jar in " + root + ", found " + jars);
        try (FileSystem to = FileSystems.newFileSystem(server); FileSystem from = FileSystems.newFileSystem(jars.getFirst());
             Stream<Path> s = Files.walk(from.getPath("/ca"))) {
            for (Path f : (Iterable<Path>) s::iterator) {
                Path t = to.getPath(f.toString());
                if (Files.isDirectory(f)) Files.createDirectories(t);
                else Files.copy(f, t, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    /** 인터넷이 잠깐 끊겨도 넘어가게 몇 번 다시 받는다. */
    private static void download(Path to) throws IOException, InterruptedException {
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(30)).build();
        IOException last = null;
        for (int attempt = 0; attempt < 6; attempt++) {
            if (attempt > 0) Thread.sleep(Math.min(30_000L, 2000L << (attempt - 1)));   // 2·4·8·16·30초
            try {
                HttpResponse<Path> r = http.send(HttpRequest.newBuilder(URI.create(PAPERCLIP_URL)).header("User-Agent", "furnace").build(),
                        HttpResponse.BodyHandlers.ofFile(to));
                if (r.statusCode() != 200) throw new IOException("GET " + PAPERCLIP_URL + " -> HTTP " + r.statusCode());
                if (!sha256(to).equals(PAPERCLIP_SHA256)) throw new IOException("downloaded Paper jar has the wrong checksum");
                return;
            } catch (IOException e) {
                last = e;
                System.out.println("[shells] download failed: " + e);
            }
        }
        throw last;
    }

    private static String sha256(Path f) throws IOException {
        try (InputStream in = Files.newInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void unzip(Path jar, Path to) throws IOException {
        FullShells.deleteTree(to);
        try (ZipFile z = new ZipFile(jar.toFile())) {
            for (var en = z.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                Path target = to.resolve(e.getName()).normalize();
                if (e.isDirectory() || !target.startsWith(to)) continue;
                Files.createDirectories(target.getParent());
                try (InputStream in = z.getInputStream(e)) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void jar(Path root, Path to) throws IOException {
        try (OutputStream os = Files.newOutputStream(to); JarOutputStream j = new JarOutputStream(os); Stream<Path> files = Files.walk(root)) {
            for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                JarEntry e = new JarEntry(root.relativize(f).toString().replace('\\', '/'));
                e.setTime(0);
                j.putNextEntry(e);
                Files.copy(f, j);
                j.closeEntry();
            }
        }
    }
}

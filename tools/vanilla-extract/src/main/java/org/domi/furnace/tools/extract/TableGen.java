package org.domi.furnace.tools.extract;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/**
 * 서버가 읽는 블록·아이템·엔티티·레지스트리 표를 바닐라 서버 jar 에서 만든다. 배포 jar 에는 표 대신 이 도구와 미리 컴파일한
 * 추출기가 실리고, 첫 기동 때 따로 된 JVM 에서 {@code main} 이 돈다.
 *
 * <pre>
 * compile &lt;판&gt; &lt;캐시&gt; &lt;클래스 폴더&gt;                      빌드 때: 추출기를 컴파일한다(결과에 Mojang 코드는 없다)
                                                          표 자원 이름 목록(furnace-tables.txt)도 함께 쓴다(배포 jar 에서 뺄 목록)
 * &lt;작업 폴더&gt; &lt;바닐라 서버 jar&gt; &lt;클래스 폴더&gt; &lt;결과 폴더&gt; &lt;판&gt;   첫 기동: 표를 만든다
 * </pre>
 */
public final class TableGen {
    /** 도구 결과 경로에서 서버 자원 뿌리. 이 아래로만 쓰는 도구가 실행 때 도는 도구다. */
    static final String RESOURCES = "furnace-server/src/main/resources/";

    private TableGen() {}

    static List<Tool> runtimeTools() {
        return Tools.all().values().stream()
                .filter(t -> t.byDefault() && !t.outputs().isEmpty() && t.outputs().stream().allMatch(o -> o.dest().startsWith(RESOURCES)))
                .toList();
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8));
        if (args[0].equals("compile")) {
            compile(args[1], Path.of(args[2]), Path.of(args[3]));
        } else {
            generate(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]), Path.of(args[3]), args[4]);
        }
        System.exit(0);
    }

    private static Options options(String mc, Path cache) {
        Options o = Options.parse(new String[] {"--mc", mc, "--cache", cache.toString()});
        o.out = cache.resolve("out");
        o.repo = cache;
        return o;
    }

    static void compile(String mc, Path cache, Path classes) throws IOException {
        Options o = options(mc, cache);
        Prepared p = new Preparer(o).prepare(false);
        Runner runner = new Runner(o, p);
        runner.compile(runtimeTools());
        if (!runner.compileFailures().isEmpty()) throw new IOException("추출기 컴파일 실패: " + runner.compileFailures());
        Preparer.deleteTree(classes);
        Path from = runner.classesDir();
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Path to = classes.resolve(from.relativize(f).toString());
                Files.createDirectories(to.getParent());
                Files.copy(f, to, StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
        List<String> tables = new ArrayList<>();
        for (Tool t : runtimeTools())
            for (Tool.Output output : t.outputs()) tables.add(Tools.fill(output.dest().substring(RESOURCES.length()), mc, p.protocol()));
        Files.write(classes.resolve("furnace-tables.txt"), tables, java.nio.charset.StandardCharsets.UTF_8);
    }

    static void generate(Path work, Path vanillaJar, Path classes, Path out, String mc) throws Exception {
        Options o = options(mc, work);
        // 서버가 이미 받은 jar 를 캐시 자리에 두면 다시 받지 않는다(sha1 은 Preparer 가 확인한다)
        if (Files.isRegularFile(vanillaJar)) {
            Files.createDirectories(work.resolve(mc));
            Files.copy(vanillaJar, work.resolve(mc).resolve("server.jar"), StandardCopyOption.REPLACE_EXISTING);
        }
        System.out.println("[tables] preparing the vanilla " + mc + " server");
        Prepared p = new Preparer(o).prepare();
        List<URL> cp = new ArrayList<>();
        cp.add(p.serverJar().toUri().toURL());
        for (Path l : p.libraries()) cp.add(l.toUri().toURL());
        cp.add(classes.toUri().toURL());
        System.setProperty("furnace.mc", mc);
        List<Tool> tools = runtimeTools();
        // 추출기는 JVM 하나에서 차례로 돈다(바닐라 부트스트랩은 한 번이면 된다)
        try (URLClassLoader loader = new URLClassLoader(cp.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Thread.currentThread().setContextClassLoader(loader);
            int done = 0;
            for (Tool t : tools) {
                List<Path> outs = new ArrayList<>();
                for (Tool.Output output : t.outputs()) {
                    Path file = out.resolve(Tools.fill(output.dest().substring(RESOURCES.length()), mc, p.protocol()));
                    Files.createDirectories(file.getParent());
                    outs.add(output.gzipAfter() ? Runner.stripGz(file) : file);
                }
                List<String> a = new ArrayList<>();
                if (t.args().isEmpty()) {
                    for (Path x : outs) a.add(x.toString());
                } else {
                    for (String template : t.args()) {
                        // 첫 기동에는 저장소가 없다: {fresh:…} 는 앞 도구가 결과 폴더에 쓴 파일이다
                        String t2 = template.startsWith("{fresh:") ? "{repo}/" + template.substring("{fresh:".length(), template.length() - 1) : template;
                        String v = t2.replace("{serverJar}", p.serverJar().toString())
                                .replace("{generated}", p.generated().toString())
                                .replace("{repo}/" + RESOURCES, out.toString().replace('\\', '/') + "/")
                                .replace("{mc}", mc);
                        for (int i = 0; i < outs.size(); i++) v = v.replace("{out" + i + "}", outs.get(i).toString());
                        a.add(Tools.fill(v, mc, p.protocol()));
                    }
                }
                loader.loadClass(t.entry()).getMethod("main", String[].class).invoke(null, (Object) a.toArray(String[]::new));
                for (int i = 0; i < outs.size(); i++) {
                    if (!t.outputs().get(i).gzipAfter()) continue;
                    Runner.gzip(outs.get(i), outs.get(i).resolveSibling(outs.get(i).getFileName() + ".gz"));
                    Files.delete(outs.get(i));
                }
                System.out.println("[tables] " + ++done + "/" + tools.size() + " " + t.id());
            }
        }
    }
}

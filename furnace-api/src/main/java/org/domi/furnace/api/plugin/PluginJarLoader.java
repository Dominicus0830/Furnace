// 플러그인 jar 하나의 클래스로더 몸통: 부모(서버·공유 라이브러리) → 자기 jar → libraries jar → 다른 플러그인 jar 순으로 찾는다.
// 형식 어댑터는 이것을 상속해 자기 형식이 약속한 모양의 로더를 준다(PluginFormat#classLoader — Bukkit 어댑터는 Paper 처럼 PluginClassLoader).
package org.domi.furnace.api.plugin;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PluginJarLoader extends URLClassLoader {
    static {
        ClassLoader.registerAsParallelCapable();
    }

    /** 서버가 맡는 몫: 다른 플러그인 jar 에서 찾기와 변환 실패 알림. */
    public interface Host {
        /** 다른 플러그인 jar 의 클래스(없으면 null). */
        Class<?> findInOthers(String name, PluginJarLoader asking);

        /** 다른 플러그인 jar 의 클래스 파일(정의하지 않는다, 없으면 null). */
        byte[] classFileInOthers(String internalName, PluginJarLoader asking);

        /** 변환기가 클래스를 읽지 못해 원래 바이트로 올린다. first 는 이 jar 에서 처음인가. */
        void transformFailed(Path jar, String className, RuntimeException cause, boolean first);
    }

    /**
     * 로더 하나를 만드는 데 드는 것.
     *
     * @param jar           읽을 jar(개발 모드에서는 사본)
     * @param shadowCopy    jar 가 사본인가(닫은 뒤 서버가 지운다)
     * @param libraries     플러그인 jar 뒤에 붙는 라이브러리 jar — 플러그인 자기 클래스가 먼저
     * @param transformer   바이트 변환기(없으면 null) — 플러그인 jar 와 libraries jar 의 클래스에 쓴다
     * @param parent        부모 로더
     * @param ownResources  true 면 리소스를 이 jar(+ libraries)에서만 찾는다 — Paper 처럼 서버 jar 의 같은 이름 파일이 플러그인 것을 가리거나,
     *                      플러그인에 없는 서버 파일이 보이지 않게(A15-02). 클래스 찾기 순서는 바꾸지 않는다
     * @param host          서버(시험에서는 null)
     */
    public record Spec(Path jar, boolean shadowCopy, List<Path> libraries, ClassTransformer transformer, ClassLoader parent, boolean ownResources, Host host) {}

    private final Host host;
    /** 개발 모드에서 읽는 jar 사본(닫은 뒤 지운다). 아니면 null. */
    private final Path shadow;
    /** 이 로더가 클래스를 빌려 온 플러그인 이름 — 그 플러그인을 다시 읽으면 이 플러그인도 다시 읽어야 한다. */
    private final Set<String> borrowed = ConcurrentHashMap.newKeySet();
    /** 이 jar 의 플러그인(메인 클래스를 만든 뒤 정해진다) — 프로파일러가 작업 클래스로 주인을 찾을 때 쓴다. */
    private volatile FurnacePlugin owner;
    /** 관리자 밖에서 닫혔을 때 알릴 곳(관리자가 불러온 뒤 정한다). 한 번만 부른다. */
    private volatile java.util.function.Consumer<PluginJarLoader> closedByOther;

    public PluginJarLoader(Spec spec) throws MalformedURLException {
        super(urls(spec.jar(), spec.libraries()), spec.parent());
        this.host = spec.host();
        this.shadow = spec.shadowCopy() ? spec.jar() : null;
        this.ownResources = spec.ownResources();
        this.transformer = spec.transformer();
        this.jarPath = spec.jar();
        this.jarUrl = spec.jar().toUri().toURL();
        this.libraries = List.copyOf(spec.libraries());
    }

    private final boolean ownResources;
    private final ClassTransformer transformer;
    private final Path jarPath;
    private final URL jarUrl;
    /** 처음 클래스를 찾을 때 연다(클래스 바이트를 직접 읽는다). close 에서 닫는다. */
    private java.util.jar.JarFile jarFile;
    /** libraries jar(이 순서로 찾는다)와 연 것들. */
    private final List<Path> libraries;
    private final Map<Path, java.util.jar.JarFile> libraryJars = new HashMap<>();
    /** close 뒤에는 jar 를 다시 열지 않는다(URLClassLoader 처럼 찾기가 실패한다). */
    private boolean closed;
    private volatile boolean transformWarned;

    /** libraries jar 하나(처음 찾을 때 연다, close 에서 닫는다). 닫혔으면 IOException. */
    private synchronized java.util.jar.JarFile libraryJar(Path lib) throws IOException {
        if (closed) throw new IOException("closed plugin loader: " + jarPath.getFileName());
        java.util.jar.JarFile jf = libraryJars.get(lib);
        if (jf == null) {
            if (!Files.isRegularFile(lib)) return null;
            jf = new java.util.jar.JarFile(lib.toFile(), true, java.util.zip.ZipFile.OPEN_READ, Runtime.version());
            libraryJars.put(lib, jf);
        }
        return jf;
    }

    private synchronized java.util.jar.JarFile jar() throws IOException {
        if (closed) throw new IOException("closed plugin loader: " + jarPath.getFileName());
        if (jarFile == null) jarFile = new java.util.jar.JarFile(jarPath.toFile(), true, java.util.zip.ZipFile.OPEN_READ, Runtime.version());
        return jarFile;
    }

    /**
     * 이 jar 에서 찾는다. 변환기가 있으면 플러그인 jar 의 클래스 바이트를 읽어 변환기를 거쳐 정의한다 — 코드 출처(URL·서명자)와 패키지 정의는
     * URLClassLoader 와 같게 둔다(getProtectionDomain().getCodeSource() 로 자기 jar 를 찾는 플러그인이 있다).
     * libraries jar 의 클래스도 같은 변환기를 거친다(PR 690 검토 조건 1 — 필드 리다이렉트 거울을 라이브러리 리플렉션 도우미가 조용히 읽지 않게).
     * 변환기가 없거나 바꿀 것이 없으면 원래 바이트로 정의한다. URLClassLoader 에 맡기지 않는 까닭은 {@link #domain}.
     */
    private Class<?> findOwn(String name) throws ClassNotFoundException { return findOwn(name, true); }

    private Class<?> findOwn(String name, boolean libraries) throws ClassNotFoundException {
        String path = name.replace('.', '/').concat(".class");
        java.util.jar.JarFile jf;
        java.util.jar.JarEntry entry;
        byte[] raw;
        try {
            jf = jar();
            entry = jf.getJarEntry(path);
            if (entry == null) {
                if (!libraries) throw new ClassNotFoundException(name);
                return findLibrary(name, path);
            }
            raw = read(jf, entry);
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
        byte[] t = transform(name, raw);
        return define(name, t != null ? t : raw, jf, jarUrl, entry);
    }

    /** libraries jar(순서대로 — URLClassLoader 와 같은 순서)에서 찾아 변환기를 거친다. 나머지 주소(jar 파일이 아닌 것)는 URLClassLoader 에 맡긴다. */
    private Class<?> findLibrary(String name, String path) throws ClassNotFoundException {
        for (Path lib : searchedJars()) {
            java.util.jar.JarFile jf;
            java.util.jar.JarEntry entry;
            byte[] raw;
            try {
                jf = libraryJar(lib);
                if (jf == null) continue;
                entry = jf.getJarEntry(path);
                if (entry == null) continue;
                raw = read(jf, entry);
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
            byte[] t = transform(name, raw);
            try {
                return define(name, t != null ? t : raw, jf, lib.toUri().toURL(), entry);
            } catch (MalformedURLException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
        return super.findClass(name);
    }

    /**
     * 변환기를 거칠 라이브러리 jar 들: 자동 로딩이 받아 둔 것 + 플러그인이 실행 중에 이 로더의 클래스패스에 더한 jar 파일(Libby 같은 라이브러리 내려받기
     * 도우미가 {@code addURL} 로 붙인다 — Paper 는 그런 jar 도 이름 바꾸기를 거친다). 순서는 URLClassLoader 와 같다.
     */
    private List<Path> searchedJars() {
        URL[] urls = getURLs();
        if (urls.length <= 1 + libraries.size()) return libraries;
        List<Path> all = new ArrayList<>(libraries);
        for (URL u : urls) {
            if (u.equals(jarUrl) || !"file".equals(u.getProtocol()) || !u.getPath().endsWith(".jar")) continue;
            try {
                Path p = Path.of(u.toURI());
                if (!all.contains(p)) all.add(p);
            } catch (java.net.URISyntaxException | RuntimeException ignored) {
                // 경로로 바꿀 수 없는 주소는 URLClassLoader 에 맡긴다
            }
        }
        return all;
    }

    /** 다 읽어야 서명자를 알 수 있다(JarEntry.getCodeSigners). */
    private static byte[] read(java.util.jar.JarFile jf, java.util.jar.JarEntry entry) throws IOException {
        try (java.io.InputStream in = jf.getInputStream(entry)) {
            return in.readAllBytes();
        }
    }

    /** 변환기를 거친 바이트(바꿀 것이 없거나 변환기가 못 읽으면 null). 정의할 수 없는 클래스면 변환기의 거절을 그대로 던진다. */
    private byte[] transform(String name, byte[] raw) {
        if (transformer == null) return null;
        try {
            return transformer.transform(this::classFile, name, raw);
        } catch (UnsupportedOperationException refused) {
            throw refused;   // 이 서버에서 정의할 수 없는 클래스(ClassTransformer 계약) — 원래 바이트로 올리지 않는다
        } catch (RuntimeException e) {
            // 변환기가 못 읽는 클래스(이상한 바이트코드)는 원래 바이트로 — 그 클래스가 변환이 필요한 이름을 쓰면 그 자리에서 실패한다
            boolean first = !transformWarned;
            transformWarned = true;
            if (host != null) host.transformFailed(jarPath, name, e, first);
            return null;
        }
    }

    /** URLClassLoader 와 같게: 패키지는 그 jar 의 매니페스트로, 코드 출처는 그 jar URL·서명자로. */
    private Class<?> define(String name, byte[] bytes, java.util.jar.JarFile jf, URL from, java.util.jar.JarEntry entry) throws ClassNotFoundException {
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            String pkg = name.substring(0, dot);
            if (getDefinedPackage(pkg) == null) {
                try {
                    java.util.jar.Manifest man = jf.getManifest();
                    if (man != null) definePackage(pkg, man, from);
                    else definePackage(pkg, null, null, null, null, null, null, null);
                } catch (IllegalArgumentException race) {
                    // 다른 스레드가 먼저 정의했다
                } catch (IOException e) {
                    throw new ClassNotFoundException(name, e);
                }
            }
        }
        return defineClass(name, bytes, 0, bytes.length, domain(new java.security.CodeSource(from, entry.getCodeSigners())));
    }

    private final Map<java.security.CodeSource, java.security.ProtectionDomain> domains = new ConcurrentHashMap<>();

    /**
     * 코드 출처마다 하나인 보호 영역. URLClassLoader 와 달리 로더 칸을 비운다 — 새 스레드는 만들 때 호출 스택에 있던 보호 영역을 평생 쥐므로
     * (Thread.inheritedAccessControlContext), 플러그인이 부른 자리에서 서버·JDK 의 풀 스레드가 생기면 내린 플러그인이 그 스레드와 함께 남는다.
     */
    private java.security.ProtectionDomain domain(java.security.CodeSource cs) {
        return domains.computeIfAbsent(cs, k -> new java.security.ProtectionDomain(k, getPermissions(k), null, null));
    }

    /**
     * 변환기용 클래스 파일 읽기(정의하지 않는다): 이 jar·libraries jar(자기 URL 만 — 부모 서버 jar 는 보지 않는다), 없으면 다른 플러그인 jar.
     * 필드 리다이렉트가 의존 플러그인·라이브러리 상위 클래스를 끝까지 따라간다(Paper 에서 보이는 클래스는 여기서도 보인다).
     */
    byte[] classFile(String internalName) {
        byte[] b = localClassFile(internalName);
        return b != null || host == null ? b : host.classFileInOthers(internalName, this);
    }

    /** 이 로더 자신의 URL(플러그인 jar + libraries jar)에서만. 닫혔으면 null. */
    public byte[] localClassFile(String internalName) {
        URL u = findResource(internalName + ".class");
        if (u == null) return null;
        try (java.io.InputStream in = u.openStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public void close() throws IOException {
        java.util.function.Consumer<PluginJarLoader> h = closedByOther;
        closedByOther = null;
        try {
            super.close();
            if (h != null) h.accept(this);
        } finally {
            synchronized (this) {
                closed = true;
                try {
                    if (jarFile != null) {
                        jarFile.close();
                        jarFile = null;
                    }
                } finally {
                    for (java.util.jar.JarFile jf : libraryJars.values()) {
                        try {
                            jf.close();
                        } catch (IOException ignored) {
                            // 나머지도 닫는다
                        }
                    }
                    libraryJars.clear();
                }
            }
        }
    }

    private static URL[] urls(Path jar, List<Path> libraries) throws MalformedURLException {
        URL[] out = new URL[1 + libraries.size()];
        out[0] = jar.toUri().toURL();
        for (int i = 0; i < libraries.size(); i++) out[i + 1] = libraries.get(i).toUri().toURL();
        return out;
    }

    /** 서버용: 다른 플러그인에서 클래스를 빌렸다. */
    public void borrowedFrom(String plugin) { borrowed.add(plugin.toLowerCase(Locale.ROOT)); }

    /** 서버용: 클래스를 빌려 온 플러그인 이름(소문자). */
    public Set<String> borrowed() { return borrowed; }

    /** 서버용: 개발 모드 사본(아니면 null). */
    public Path shadow() { return shadow; }

    @Override
    public URL getResource(String name) {
        return ownResources ? findResource(name) : super.getResource(name);
    }

    @Override
    public java.util.Enumeration<URL> getResources(String name) throws IOException {
        return ownResources ? findResources(name) : super.getResources(name);
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        try {
            return findOwn(name);
        } catch (ClassNotFoundException e) {
            Class<?> c = host == null ? null : host.findInOthers(name, this);
            if (c == null) c = findElsewhere(name);
            if (c != null) return c;
            throw e;
        }
    }

    /** 자기 것도 다른 플러그인 것도 아닌 클래스를 찾을 마지막 자리(형식 어댑터가 덮어쓴다). 없으면 null. */
    protected Class<?> findElsewhere(String name) { return null; }

    /** 이 jar 와 libraries 에서만 찾는다(없으면 null). 다른 로더가 부를 때 — 서로 묻다가 무한히 도는 것을 막는다). */
    public Class<?> findLocal(String name) { return findLocal(name, true); }

    /** libraries=false 면 플러그인 jar 만 본다. */
    private Class<?> findLocal(String name, boolean libraries) {
        synchronized (getClassLoadingLock(name)) {
            Class<?> c = findLoadedClass(name);
            if (c != null) return libraries || jarUrl.equals(c.getProtectionDomain().getCodeSource().getLocation()) ? c : null;
            try {
                return findOwn(name, libraries);
            } catch (ClassNotFoundException e) {
                return null;
            }
        }
    }

    /**
     * 다른 플러그인에게 내줄 클래스(없으면 null): 이 로더가 스스로 쓰는 것과 같은 클래스여야 한다. 부모(서버)에 같은 이름이 있으면 자기 jar 의
     * 사본을 내주지 않는다 — 자기는 부모 것을 쓰므로, 사본을 정의하면 한 이름에 클래스가 둘이 된다(slf4j 를 라이브러리로 받는 플러그인).
     *
     * @param libraries     라이브러리 jar 도 볼 것인가
     * @param parentClasses 부모에 있는 이름이면 부모의 클래스를 줄 것인가(false 면 없다고 답한다)
     */
    protected final Class<?> findForOthers(String name, boolean libraries, boolean parentClasses) {
        Class<?> loaded;
        synchronized (getClassLoadingLock(name)) {
            loaded = findLoadedClass(name);   // 이 로더를 거쳐 온 부모·다른 플러그인의 클래스일 수도 있다
        }
        if (loaded == null || loaded.getClassLoader() != this) {
            try {
                Class<?> c = Class.forName(name, false, getParent());
                return parentClasses ? c : null;
            } catch (ClassNotFoundException e) {
                // 부모에 없다 — 자기 것을 본다
            }
            if (loaded != null) return null;
        }
        return findLocal(name, libraries);
    }

    /** 라이브러리 jar 를 받았는가. */
    protected final boolean hasLibraries() { return !libraries.isEmpty(); }

    /** 서버용: 이 로더의 플러그인과, 관리자 밖에서 닫혔을 때 알릴 곳을 정한다. closed 가 null 이면 더는 알리지 않는다. */
    public void owner(FurnacePlugin plugin, java.util.function.Consumer<PluginJarLoader> closed) {
        owner = plugin;
        closedByOther = closed;
    }

    /** 이 로더의 플러그인(아직 만들지 않았으면 null). */
    public FurnacePlugin owner() { return owner; }

    /** 서버용: 이 플러그인을 클래스 찾기 범위에서 뺐다(로더는 나중에 닫힌다). */
    public void detached() {}
}

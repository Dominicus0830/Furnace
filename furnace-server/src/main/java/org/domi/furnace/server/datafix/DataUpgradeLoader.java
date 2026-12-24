// SPDX-License-Identifier: GPL-3.0-only
// furnace-datafix 를 처음 필요할 때 올린다. 서버 jar(또는 lib/)의 META-INF/furnace/datafix/ 에 jar 째로 실린 것을 꺼내 자기 로더로 올린다 —
// 호환 계층의 껍데기에 Paper 의 ca.spottedleaf.dataconverter 가 따로 있어도 우리 것이 쓰이게, 이 jar 들의 클래스는 자기 것을 먼저 본다.
package org.domi.furnace.server.datafix;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class DataUpgradeLoader {

    private static final Logger LOG = LoggerFactory.getLogger(DataUpgrade.class);
    static final String DIR = "META-INF/furnace/datafix/";
    static final String INDEX = DIR + "index.txt";
    /** 서버 jar 가 이미 싣는 Guava(ServerLibraries 의 것). 같은 파일을 두 번 싣지 않는다. */
    private static final String LIBRARIES = "META-INF/furnace/libraries/";
    private static final List<String> SHARED = List.of("guava-32.1.2-jre.jar", "failureaccess-1.0.1.jar");
    private static final String IMPL = "org.domi.furnace.datafix.DataConverterImpl";
    /** 꺼낼 폴더(기본: 서버 폴더의 cache/furnace-datafix). */
    static final String DIR_PROPERTY = "furnace.datafix.dir";

    private static DataUpgrade.Converter converter;
    private static Throwable failure;
    private static boolean tried;

    private DataUpgradeLoader() {}

    /** 없거나 올리지 못하면 null(까닭은 {@link #failure}). */
    static synchronized DataUpgrade.Converter converter() {
        if (!tried) {
            tried = true;
            try {
                converter = load(DataUpgradeLoader.class.getClassLoader());
            } catch (VirtualMachineError e) {
                tried = false;
                throw e;
            } catch (Throwable e) {
                failure = e;
                LOG.error(Lang.t("datafix.load-failed"), e);
            }
        }
        return converter;
    }

    static synchronized Throwable failure() {
        return failure;
    }

    /** 시험용: 변환기를 바꿔 넣는다. null 이면 다음에 다시 올린다. */
    static synchronized void replaceForTest(DataUpgrade.Converter replacement) {
        converter = replacement;
        failure = null;
        tried = replacement != null;
    }

    private static DataUpgrade.Converter load(ClassLoader source) throws Exception {
        ClassLoader loader = source;
        byte[] index = read(source, INDEX);
        if (index != null) {
            Path dir = Path.of(System.getProperty(DIR_PROPERTY, "cache/furnace-datafix"));
            Files.createDirectories(dir);
            List<URL> urls = new ArrayList<>();
            for (String line : new String(index, StandardCharsets.UTF_8).split("\n")) {
                String name = line.trim();
                if (name.isEmpty()) continue;
                if (name.contains("/") || name.contains("\\") || name.contains("..")) throw new IOException("suspicious jar name: " + name);
                urls.add(extract(source, DIR + name, dir, name).toUri().toURL());
            }
            for (String name : SHARED) {
                String resource = source.getResource(LIBRARIES + name) != null ? LIBRARIES + name : DIR + name;
                urls.add(extract(source, resource, dir, name).toUri().toURL());
            }
            loader = new OwnFirstLoader(urls.toArray(URL[]::new), source);
        }
        // 색인이 없으면(개발 실행에서 모듈이 클래스패스에 바로 있음) 서버 로더에서 찾는다
        return (DataUpgrade.Converter) Class.forName(IMPL, true, loader).getConstructor().newInstance();
    }

    private static byte[] read(ClassLoader source, String resource) throws IOException {
        try (InputStream in = source.getResourceAsStream(resource)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    /** 파일 이름에 내용 sha256 앞 16자를 붙여, 같은 내용이면 다시 쓰지 않는다. */
    private static Path extract(ClassLoader source, String resource, Path dir, String name) throws IOException {
        byte[] bytes = read(source, resource);
        if (bytes == null) throw new IOException("missing bundled jar: " + resource);
        String base = name.endsWith(".jar") ? name.substring(0, name.length() - 4) : name;
        String hash = sha256(bytes);
        Path target = dir.resolve(base + "-" + hash.substring(0, 16) + ".jar");
        if (!Files.exists(target) || !hash.equals(sha256(Files.readAllBytes(target)))) {
            Path tmp = Files.createTempFile(dir, base, ".tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        return target;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 자기 jar 에 있는 클래스는 자기 것, 나머지(JDK·서버·gson·slf4j)는 서버 로더. */
    private static final class OwnFirstLoader extends URLClassLoader {
        static {
            registerAsParallelCapable();
        }

        OwnFirstLoader(URL[] urls, ClassLoader parent) {
            super("furnace-datafix", urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("java.")) return super.loadClass(name, resolve);
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    try {
                        c = findClass(name);
                    } catch (ClassNotFoundException e) {
                        return super.loadClass(name, resolve);
                    }
                }
                if (resolve) resolveClass(c);
                return c;
            }
        }
    }
}

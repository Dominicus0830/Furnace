package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 예전에 던지던 내부 메서드 가운데 실제 플러그인이 부르는 것({@link ShimCalledInternalsProbe}). */
@Tag("full-shells")
class CalledInternalsShellTest {

    @Test
    void internalsThatPluginsCallAnswer() throws Exception {
        Path jar = null;
        for (String line : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.classpath")), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            try (ZipFile z = new ZipFile(line.trim())) {
                if (z.getEntry("data/minecraft/recipes/stick.json") != null) {
                    jar = Path.of(line.trim());
                    break;
                }
            } catch (java.io.IOException notAZip) {
                // 폴더·다른 것
            }
        }
        assertTrue(jar != null, "no vanilla jar with the built-in data pack on the vanilla classpath");
        Path root = Files.createTempDirectory("o3-called-internals-vanilla");
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var it = z.entries();
            while (it.hasMoreElements()) {
                ZipEntry e = it.nextElement();
                if (e.isDirectory() || !e.getName().startsWith("data/")) continue;
                Path target = root.resolve(e.getName()).normalize();
                assertTrue(target.startsWith(root), e.getName());
                Files.createDirectories(target.getParent());
                try (InputStream in = z.getInputStream(e)) {
                    Files.copy(in, target);
                }
            }
        }
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimCalledInternalsProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), p.getMethod("run", String.class).invoke(null, root.toString()));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

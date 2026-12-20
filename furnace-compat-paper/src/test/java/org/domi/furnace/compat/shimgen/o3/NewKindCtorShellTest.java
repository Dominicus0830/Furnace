package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 새 아이템·블록 종류 생성자(2026-12-20): 하위 아이템·블록 생성자 몸통 복사는 상위 생성자 부름까지만 옮겨지고, 손 Item(Properties)·Block(Properties) 가
 * Paper 처럼 얼린 레지스트리에서 던진다({@link NewKindCtorProbe}). 잘린 생성자를 가진 클래스가 전부 검증을 지나는지도 본다.
 */
@Tag("full-shells")
class NewKindCtorShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void newItemAndBlockKindsThrowLikePaper() throws Exception {
        List<String> names = new ArrayList<>();
        try (ZipFile z = new ZipFile(Path.of(System.getProperty("furnace.fullShells.jar")).toFile())) {
            z.stream().map(e -> e.getName())
                    .filter(n -> n.endsWith(".class") && (n.startsWith("net/minecraft/world/item/") || n.startsWith("net/minecraft/world/level/block/")))
                    .forEach(n -> names.add(n.substring(0, n.length() - 6).replace('/', '.')));
        }
        List<URL> urls = ShimLoaderUrls.urls();
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(NewKindCtorProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            List<String> failures = (List<String>) p.getMethod("run", List.class).invoke(null, names);
            assertEquals(List.of(), failures);
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

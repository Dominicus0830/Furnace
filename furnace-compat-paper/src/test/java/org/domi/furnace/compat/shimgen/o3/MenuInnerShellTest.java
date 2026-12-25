package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 서버가 연 석재 절단기·거래 창의 안쪽 메서드({@link ShimMenuInnerProbe}). */
@Tag("full-shells")
class MenuInnerShellTest {

    @Test
    void serverWindowInnerListsReadAndWriteTheServer() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(ShimMenuInnerProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), p.getMethod("run", String.class).invoke(null, VanillaPacks.unpack().toString()));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

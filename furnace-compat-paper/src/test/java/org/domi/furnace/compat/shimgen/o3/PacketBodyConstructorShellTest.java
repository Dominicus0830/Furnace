package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URLClassLoader;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** 플러그인이 반사로 부르는 {@code new XxxPacket(FriendlyByteBuf)}(Paper 몸통)가 와이어 본문을 읽는가. */
@Tag("full-shells")
class PacketBodyConstructorShellTest {

    @Test
    @SuppressWarnings("unchecked")
    void bufferConstructorsReadTheWireBody() throws Exception {
        ClassLoader old = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader shim = new URLClassLoader("shim", ShimLoaderUrls.urls().toArray(java.net.URL[]::new), ClassLoader.getPlatformClassLoader())) {
            Class<?> p = Class.forName(PacketBodyConstructorProbe.class.getName(), true, shim);
            assertTrue(p.getClassLoader() == shim, "probe must come from the isolated loader");
            Thread.currentThread().setContextClassLoader(shim);
            assertEquals(List.of(), (List<String>) p.getMethod("run").invoke(null));
        } finally {
            Thread.currentThread().setContextClassLoader(old);
        }
    }
}

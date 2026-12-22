package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * NMS shim 4번 묶음: {@code RegionFileVersion}·{@code DedicatedServer#forceSynchronousWrites} — Orebfuscator 가 자기 캐시 폴더에 바닐라 지역 파일 형식으로 읽고
 * 쓴다. 지역 파일 {@code RegionFile} 자체는 전체 껍데기의 Paper 몸통이라 {@code RegionStorageShellTest} 가 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsRegionFileTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() { server = FurnaceTestServer.builder().failFast(false).plugin(CompatTestPlugin.class).start(); }

    @AfterAll
    void stop() { server.close(); }

    /** 바닐라 RegionFileVersion.wrap: 종류마다 자기 압축으로 감싸고, custom 은 던진다. */
    @Test
    void versionsWrapStreams() throws IOException {
        byte[] text = "region ".repeat(700).getBytes();
        for (var v : new RegionFileVersion[] {RegionFileVersion.VERSION_GZIP, RegionFileVersion.VERSION_DEFLATE, RegionFileVersion.VERSION_NONE, RegionFileVersion.VERSION_LZ4}) {
            var bytes = new java.io.ByteArrayOutputStream();
            try (var out = v.wrap(bytes)) {
                out.write(text);
            }
            assertEquals(v == RegionFileVersion.VERSION_NONE, bytes.size() == text.length, "압축 종류 " + v.getId());
            try (var in = v.wrap(new java.io.ByteArrayInputStream(bytes.toByteArray()))) {
                assertArrayEquals(text, in.readAllBytes());
            }
        }
        assertThrows(UnsupportedOperationException.class, () -> RegionFileVersion.VERSION_CUSTOM.wrap(new java.io.ByteArrayInputStream(text)));
        assertEquals(5, RegionFileVersion.VERSIONS.size());
    }

    @Test
    void versionsAndRefusals() throws IOException {
        assertEquals(3, RegionFileVersion.VERSION_NONE.getId());
        assertSame(RegionFileVersion.VERSION_LZ4, RegionFileVersion.fromId(4));
        assertNull(RegionFileVersion.fromId(9));
        assertTrue(RegionFileVersion.isValidVersion(127));
        assertSame(RegionFileVersion.VERSION_DEFLATE, RegionFileVersion.getCompressionFormat(), "서버 기본 deflate");
        assertFalse(DedicatedServer.INSTANCE.forceSynchronousWrites(), "시험 서버는 sync-chunk-writes 기본(거짓)");
    }
}

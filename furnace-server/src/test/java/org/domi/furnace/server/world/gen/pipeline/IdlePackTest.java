// 생성이 멎은 월드의 저장소는 펼친 섹션을 들고 있지 않고(수백 MB), 압축해 두었다가 이어서 만들어도 청크가 똑같다.
package org.domi.furnace.server.world.gen.pipeline;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.maintenance.MemoryWatch;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdlePackTest {

    private static NoiseWorldSource source(long seed) throws Exception {
        return NoiseWorldSource.overworld(seed, BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    /** 팔레트 순서와 칸 배열까지(저장·전송 바이트가 같아야 한다). */
    private static String layout(ChunkColumn c, int i) {
        var b = c.sections()[i].blocksPacked();
        StringBuilder sb = new StringBuilder().append(b.bits()).append(':');
        for (int k = 0; k < b.paletteSize(); k++) sb.append(b.paletteValue(k)).append(',');
        return sb.append(java.util.Arrays.hashCode(b.rawCopy())).toString();
    }

    @AfterEach
    void roomy() { MemoryWatch.filling(false); }

    /** full: 힙이 많이 차서 팔레트까지 압축해 두는 때. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void packingBetweenRequestsKeepsTheSameChunks(boolean full) throws Exception {
        MemoryWatch.filling(full);
        NoiseWorldSource plain = source(777L), packed = source(777L);
        plain.pipeline().packPristine = false;   // 하나는 끝까지 펼친 채, 하나는 원형을 만들자마자 + 요청 사이마다 압축
        for (int z = 3; z <= 4; z++) {
            for (int x = -2; x <= 0; x++) {
                ChunkColumn p = plain.pipeline().generateShared(x, z).join(), q = packed.pipeline().generateShared(x, z).join();
                String at = "청크 " + x + "," + z;
                for (int i = 0; i < p.sections().length; i++) {
                    assertArrayEquals(p.sections()[i].blocks(), q.sections()[i].blocks(), at + " 섹션 " + i);
                    assertEquals(p.sections()[i].randomTickingParts(), q.sections()[i].randomTickingParts(), at + " 무작위 틱 " + i);
                    assertEquals(p.sections()[i].nonAirCount(), q.sections()[i].nonAirCount(), at + " 비공기 수 " + i);
                    assertEquals(layout(p, i), layout(q, i), at + " 팔레트 " + i);
                }
                assertTrue(plain.pipeline().unpackedProtos() > 0, "압축하지 않으면 이웃 원형이 펼쳐진 채 남는다");
                packed.pipeline().packAllNow();
                assertEquals(0, packed.pipeline().unpackedProtos());
                assertEquals(full, packed.pipeline().frozenSections() > 0);
            }
        }
    }

    @Test
    void idleStorePacksItself() throws Exception {
        NoiseWorldSource s = source(777L);
        s.pipeline().packPristine = false;
        s.pipeline().idlePackMillis = 200;
        s.pipeline().generateShared(0, 0).join();
        long end = System.nanoTime() + 20_000_000_000L;
        while (s.pipeline().unpackedProtos() > 0 && System.nanoTime() < end) Thread.sleep(100);
        assertEquals(0, s.pipeline().unpackedProtos(), "멎은 뒤에도 펼친 섹션이 남았다");
    }
}

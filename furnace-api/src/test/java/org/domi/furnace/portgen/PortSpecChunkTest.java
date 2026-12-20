package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** kind=chunk(2026-12-20): 받는 쪽은 api 월드 + 청크 첫 칸의 블록 x·z, 서버는 그 청크의 주인 region 에서 청크 칼럼을 받는다. */
class PortSpecChunkTest {

    static final String HEAD = "class net.minecraft.world.level.chunk.ChunkAccess = world.ChunkColumn kind=chunk";

    @Test
    void chunkPosLinesAreAcceptedAndShaped() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, HEAD, "  setInhabitedTime(J)V -> setInhabitedTime check=pos");
        assertEquals(List.of(), s.problems);
        String server = String.join("\n", PortGen.generate("server", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(server.contains("PortKinds.chunk(lv, selfX, selfZ,"), server);
        assertTrue(server.contains("PortGuards.ownedLevel(selfW, selfX, selfZ)"), server);
        assertTrue(compat.contains("Peers.chunk(self,"), compat);
    }

    @Test
    void chunkLinesTakeOnlyPos() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, HEAD, "  setInhabitedTime(J)V -> setInhabitedTime check=pure");
        assertTrue(s.problems.stream().anyMatch(p -> p.contains("use check=pos")), s.problems.toString());
    }
}

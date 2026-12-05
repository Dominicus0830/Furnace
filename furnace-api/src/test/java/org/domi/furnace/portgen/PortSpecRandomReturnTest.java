package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 난수(RandomSource) 반환 kind: 서버는 옛 LCG 의 48비트 상태(long)를 돌려주고 호환 쪽이 같은 상태의 shim 난수를 만든다. */
class PortSpecRandomReturnTest {

    static final String LINE = "  static a(IIJJ)Lnet/minecraft/util/RandomSource; -> a check=pure";

    @Test
    void randomReturnIsAcceptedAndShapedAsLongState() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.levelgen.WorldgenRandom = block.LegacyRandomSource kind=value", LINE);
        assertEquals(List.of(), s.problems);
        String api = String.join("\n", PortGen.generate("api", List.of(s)).values());
        String server = String.join("\n", PortGen.generate("server", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(api.contains("long legacyRandomSource$a("), api);
        assertTrue(server.contains("PortKinds.randomOut("), server);
        assertTrue(compat.contains("Peers.legacyRandom("), compat);
        assertTrue(compat.contains("public static net.minecraft.util.RandomSource "), compat);
    }
}

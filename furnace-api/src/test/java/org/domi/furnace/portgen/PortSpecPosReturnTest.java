package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 자리(BlockPos) 반환 kind(K1과 하나로): 서버는 Pos 를 돌려주고 api BlockPos 로 넘기며 호환 쪽이 새 BlockPos 로 되살린다(Peers.posOf). check=any 줄은 자리 인자(데이터)도 받는다. */
class PortSpecPosReturnTest {

    static final String LINE = "  static a(DDD)Lnet/minecraft/core/BlockPos; -> a check=pure";
    static final String ANY_LINE = "  a(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos; -> a check=any";

    @Test
    void posReturnIsAcceptedAndShapedAsApiPos() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.levelgen.DebugLevelSource = world.gen.DebugWorldSource kind=value", LINE);
        assertEquals(List.of(), s.problems);
        String api = String.join("\n", PortGen.generate("api", List.of(s)).values());
        String server = String.join("\n", PortGen.generate("server", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(api.contains("org.domi.furnace.api.world.BlockPos debugWorldSource$a("), api);
        assertTrue(server.contains("PortKinds.posOut("), server);
        assertTrue(compat.contains("Peers.posOf("), compat);
        assertTrue(compat.contains("public static net.minecraft.core.BlockPos "), compat);
    }

    @Test
    void anyLinesTakeAPosArgumentAsData() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.border.WorldBorder = world.WorldBorder kind=value:v2", ANY_LINE);
        assertEquals(List.of(), s.problems);
    }
}

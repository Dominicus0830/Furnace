package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 자리(BlockPos) 반환 kind: 서버는 Pos 를 돌려주고 BlockPos.asLong 으로 넘기며 호환 쪽이 BlockPos.of 로 되살린다. check=any 줄은 자리 인자(데이터)도 받는다. */
class PortSpecPosReturnTest {

    static final String LINE = "  static a(DDD)Lnet/minecraft/core/BlockPos; -> a check=pure";
    static final String ANY_LINE = "  a(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos; -> a check=any";

    @Test
    void posReturnIsAcceptedAndShapedAsPackedLong() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.levelgen.DebugLevelSource = world.gen.DebugWorldSource kind=value", LINE);
        assertEquals(List.of(), s.problems);
        String api = String.join("\n", PortGen.generate("api", List.of(s)).values());
        String server = String.join("\n", PortGen.generate("server", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(api.contains("long debugWorldSource$a("), api);
        assertTrue(server.contains("PortKinds.posOut("), server);
        assertTrue(compat.contains("net.minecraft.core.BlockPos.of("), compat);
        assertTrue(compat.contains("public static net.minecraft.core.BlockPos "), compat);
    }

    @Test
    void anyLinesTakeAPosArgumentAsData() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.border.WorldBorder = world.WorldBorder kind=value:v2", ANY_LINE);
        assertEquals(List.of(), s.problems);
    }
}

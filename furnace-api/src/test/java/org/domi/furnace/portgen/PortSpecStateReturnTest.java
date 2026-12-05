package org.domi.furnace.portgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 상태(BlockState) 반환 kind: 서버는 상태 번호(int)를 돌려주고 호환 쪽이 Peers.stateOf 로 shim BlockState 를 만든다(모르는 번호는 정직하게 거절 — 값 kind K1). */
class PortSpecStateReturnTest {

    static final String LINE = "  static a(II)Lnet/minecraft/world/level/block/state/BlockState; -> a check=pure";

    @Test
    void stateReturnIsAcceptedAndShapedAsInt() {
        PortSpec s = PortSpecTest.spec(PortSpecTest.HEAD, "class net.minecraft.world.level.levelgen.DebugLevelSource = world.gen.DebugWorldSource kind=value", LINE);
        assertEquals(List.of(), s.problems);
        String api = String.join("\n", PortGen.generate("api", List.of(s)).values());
        String compat = String.join("\n", PortGen.generate("compat", List.of(s)).values());
        assertTrue(api.contains("int debugWorldSource$a("), api);
        assertTrue(compat.contains("return Peers.stateOf(b().debugWorldSource$a(a0, a1), W0);"), compat);
        assertTrue(compat.contains("public static net.minecraft.world.level.block.state.BlockState "), compat);
    }
}

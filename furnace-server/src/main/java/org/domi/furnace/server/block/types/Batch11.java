// 1.21.3 실험 기능(창백한 정원) 블록 종류 등록.
package org.domi.furnace.server.block.types;

final class Batch11 {
    private Batch11() {}

    static void register() {
        Reg.type("minecraft:creaking_heart", CreakingHeartBlock::new);
        Reg.type("minecraft:mossy_carpet", MossyCarpetBlock::new);
        Reg.type("minecraft:hanging_moss", HangingMossBlock::new);
    }
}

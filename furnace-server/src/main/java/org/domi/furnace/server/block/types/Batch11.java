// 1.21.3 실험 기능(창백한 정원) 블록 종류 등록.
package org.domi.furnace.server.block.types;

final class Batch11 {
    private Batch11() {}

    static void register() {
        Reg.type("minecraft:creaking_heart", CreakingHeartBlock::new);
        Reg.type("minecraft:mossy_carpet", MossyCarpetBlock::new);
        Reg.type("minecraft:hanging_moss", HangingMossBlock::new);
        Reg.type("minecraft:bush", BushBlock::new);
        Reg.type("minecraft:firefly_bush", FireflyBushBlock::new);
        Reg.type("minecraft:cactus_flower", CactusFlowerBlock::new);
        Reg.type("minecraft:short_dry_grass", ShortDryGrassBlock::new);
        Reg.type("minecraft:tall_dry_grass", TallDryGrassBlock::new);
        Reg.type("minecraft:leaf_litter", LeafLitterBlock::new);
        Reg.type("minecraft:sand", SandBlock::new);
    }
}

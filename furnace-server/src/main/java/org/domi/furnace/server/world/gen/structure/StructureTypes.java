// 구조물 type 이름 → 구현 등록부.
package org.domi.furnace.server.world.gen.structure;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

final class StructureTypes {
    private StructureTypes() {}

    private static final Map<String, Function<StructureRegistry.Def, StructureType>> FACTORIES = new LinkedHashMap<>();

    static void registerAll(StructureEngine e) { FACTORIES.forEach(e::registerType); }

    /** 정의로 구현을 만들어 본다(데이터 팩 항목 검사). 모르는 종류거나 값이 잘못됐으면 예외. */
    static StructureType create(StructureRegistry.Def def) {
        Function<StructureRegistry.Def, StructureType> f = FACTORIES.get(def.type());
        if (f == null) throw new IllegalArgumentException("unknown structure type " + def.type());
        return f.apply(def);
    }

    static {
        FACTORIES.put("minecraft:igloo", IglooStructure::new);
        FACTORIES.put("minecraft:jigsaw", JigsawStructure::new);
        FACTORIES.put("minecraft:swamp_hut", SwampHutStructure::new);
        FACTORIES.put("minecraft:jungle_temple", d -> JungleTempleStructure.type());
        FACTORIES.put("minecraft:ruined_portal", RuinedPortalStructure::new);
        FACTORIES.put("minecraft:ocean_ruin", OceanRuinStructure::new);
        FACTORIES.put("minecraft:buried_treasure", BuriedTreasureStructure::new);
        FACTORIES.put("minecraft:ocean_monument", OceanMonumentStructure::new);
        FACTORIES.put("minecraft:stronghold", StrongholdStructure::new);
        FACTORIES.put("minecraft:shipwreck", ShipwreckStructure::new);
        FACTORIES.put("minecraft:nether_fossil", NetherFossilStructure::new);
        FACTORIES.put("minecraft:mineshaft", MineshaftStructure::new);
        FACTORIES.put("minecraft:fortress", NetherFortressStructure::new);
        FACTORIES.put("minecraft:woodland_mansion", WoodlandMansionStructure::new);
        FACTORIES.put("minecraft:end_city", EndCityStructure::new);
        FACTORIES.put("minecraft:desert_pyramid", d -> new SinglePieceStructure(
            (en, r, x, z) -> new DesertPyramidPiece(r, x, z), DesertPyramidPiece.WIDTH, DesertPyramidPiece.DEPTH) {
            @Override
            public void afterPlace(PostCtx c, StructureStart start) { DesertPyramidPiece.afterPlace(c, start); }
        });
    }
}

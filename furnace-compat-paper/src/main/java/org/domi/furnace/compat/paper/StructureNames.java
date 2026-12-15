package org.domi.furnace.compat.paper;

import java.util.List;
import java.util.Map;

/**
 * 바닐라 1.21.1 구조물·구조물 종류 키 표. 값 클래스(Structure·StructureType)의 정적 초기화가 Registry 를 부르므로,
 * Registry 초기화 중에 값 클래스를 건드리지 않도록 표는 이 클래스에 둔다.
 */
public final class StructureNames {
    private StructureNames() {}

    /** 구조물 키 → 종류 키(바닐라 1.21.1 worldgen/structure/*.json 의 type). */
    public static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("ancient_city", "jigsaw"), Map.entry("bastion_remnant", "jigsaw"), Map.entry("buried_treasure", "buried_treasure"),
            Map.entry("desert_pyramid", "desert_pyramid"), Map.entry("end_city", "end_city"), Map.entry("fortress", "fortress"),
            Map.entry("igloo", "igloo"), Map.entry("jungle_pyramid", "jungle_temple"), Map.entry("mansion", "woodland_mansion"),
            Map.entry("mineshaft", "mineshaft"), Map.entry("mineshaft_mesa", "mineshaft"), Map.entry("monument", "ocean_monument"),
            Map.entry("nether_fossil", "nether_fossil"), Map.entry("ocean_ruin_cold", "ocean_ruin"), Map.entry("ocean_ruin_warm", "ocean_ruin"),
            Map.entry("pillager_outpost", "jigsaw"), Map.entry("ruined_portal", "ruined_portal"), Map.entry("ruined_portal_desert", "ruined_portal"),
            Map.entry("ruined_portal_jungle", "ruined_portal"), Map.entry("ruined_portal_mountain", "ruined_portal"),
            Map.entry("ruined_portal_nether", "ruined_portal"), Map.entry("ruined_portal_ocean", "ruined_portal"),
            Map.entry("ruined_portal_swamp", "ruined_portal"), Map.entry("shipwreck", "shipwreck"), Map.entry("shipwreck_beached", "shipwreck"),
            Map.entry("stronghold", "stronghold"), Map.entry("swamp_hut", "swamp_hut"), Map.entry("trail_ruins", "jigsaw"),
            Map.entry("trial_chambers", "jigsaw"), Map.entry("village_desert", "jigsaw"), Map.entry("village_plains", "jigsaw"),
            Map.entry("village_savanna", "jigsaw"), Map.entry("village_snowy", "jigsaw"), Map.entry("village_taiga", "jigsaw"));

    /** 구조물 키(사전순). */
    public static final List<String> STRUCTURES = TYPES.keySet().stream().sorted().toList();

    /** 바닐라 1.21.1 structure_type 레지스트리의 키. */
    public static final List<String> TYPE_NAMES = List.of("buried_treasure", "desert_pyramid", "end_city", "fortress", "igloo", "jigsaw", "jungle_temple",
            "mineshaft", "nether_fossil", "ocean_monument", "ocean_ruin", "ruined_portal", "shipwreck", "stronghold", "swamp_hut", "woodland_mansion");
}

// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.1 StructureTypeKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class StructureTypeKeys {

    public static final TypedKey<org.bukkit.generator.structure.StructureType> BURIED_TREASURE = create(Key.key("buried_treasure"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> DESERT_PYRAMID = create(Key.key("desert_pyramid"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> END_CITY = create(Key.key("end_city"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> FORTRESS = create(Key.key("fortress"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> IGLOO = create(Key.key("igloo"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> JIGSAW = create(Key.key("jigsaw"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> JUNGLE_TEMPLE = create(Key.key("jungle_temple"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> MINESHAFT = create(Key.key("mineshaft"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> NETHER_FOSSIL = create(Key.key("nether_fossil"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> OCEAN_MONUMENT = create(Key.key("ocean_monument"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> OCEAN_RUIN = create(Key.key("ocean_ruin"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> RUINED_PORTAL = create(Key.key("ruined_portal"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> SHIPWRECK = create(Key.key("shipwreck"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> STRONGHOLD = create(Key.key("stronghold"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> SWAMP_HUT = create(Key.key("swamp_hut"));
    public static final TypedKey<org.bukkit.generator.structure.StructureType> WOODLAND_MANSION = create(Key.key("woodland_mansion"));

    private static TypedKey<org.bukkit.generator.structure.StructureType> create(final Key key) {
        return TypedKey.create(RegistryKey.STRUCTURE_TYPE, key);
    }

    private StructureTypeKeys() {
    }
}

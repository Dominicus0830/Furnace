package org.domi.furnace.compat.paper;

import java.util.List;

/** 엔티티 변종 레지스트리의 바닐라 1.21.1 키(Paper API 상수 차례 = 바닐라 등록 차례). */
public final class EntityVariantValues {

    private EntityVariantValues() {}

    public static final List<String> CAT = List.of("tabby", "black", "red", "siamese", "british_shorthair", "calico", "persian", "ragdoll", "white",
            "jellie", "all_black");
    public static final List<String> VILLAGER_PROFESSION = List.of("none", "armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman",
            "fletcher", "leatherworker", "librarian", "mason", "nitwit", "shepherd", "toolsmith", "weaponsmith");
    public static final List<String> VILLAGER_TYPE = List.of("desert", "jungle", "plains", "savanna", "snow", "swamp", "taiga");
    public static final List<String> FROG = List.of("temperate", "warm", "cold");
    public static final List<String> WOLF = List.of("pale", "spotted", "snowy", "black", "ashen", "rusty", "woods", "chestnut", "striped");
    public static final List<String> FARM_ANIMAL = List.of("temperate", "warm", "cold");
    public static final List<String> WOLF_SOUND = List.of("classic", "puglin", "sad", "angry", "grumpy", "big", "cute");
}

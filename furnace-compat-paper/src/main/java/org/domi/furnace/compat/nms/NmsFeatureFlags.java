package org.domi.furnace.compat.nms;

import java.util.Set;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;

/** 실험 기능(winter_drop)이 켜져야 쓸 수 있는 블록·아이템·엔티티 종류: 바닐라 1.21.3 등록 코드의 {@code requiredFeatures}. */
public final class NmsFeatureFlags {

    private NmsFeatureFlags() {}

    private static final FeatureFlagSet WINTER_DROP = FeatureFlagSet.of(FeatureFlags.WINTER_DROP);

    private static final Set<String> BLOCKS = Set.of("pale_oak_wood", "pale_oak_planks", "pale_oak_sapling", "pale_oak_log", "stripped_pale_oak_log",
            "stripped_pale_oak_wood", "pale_oak_leaves", "creaking_heart", "pale_oak_sign", "pale_oak_wall_sign", "pale_oak_hanging_sign",
            "pale_oak_wall_hanging_sign", "pale_oak_pressure_plate", "pale_oak_trapdoor", "potted_pale_oak_sapling", "pale_oak_button", "pale_oak_stairs",
            "pale_oak_slab", "pale_oak_fence_gate", "pale_oak_fence", "pale_oak_door", "pale_moss_block", "pale_moss_carpet", "pale_hanging_moss");

    /** 배 아이템 둘은 엔티티 종류와 이름이 같다. */
    private static final Set<String> ENTITIES = Set.of("creaking", "creaking_transient", "pale_oak_boat", "pale_oak_chest_boat");

    /** 블록 종류(minecraft 이름의 경로)의 기능 묶음. */
    public static FeatureFlagSet block(String path) { return BLOCKS.contains(path) ? WINTER_DROP : FeatureFlags.VANILLA_SET; }

    public static FeatureFlagSet entity(String path) { return ENTITIES.contains(path) ? WINTER_DROP : FeatureFlags.VANILLA_SET; }

    /** 바닐라 {@code Item.requiredFeatures} 필드: 블록 아이템·소환 알은 메서드가 블록·엔티티 종류의 값을 돌려주므로 필드는 기본값이다. */
    public static FeatureFlagSet itemField(String path) {
        return path.equals("pale_oak_boat") || path.equals("pale_oak_chest_boat") ? WINTER_DROP : FeatureFlags.VANILLA_SET;
    }

    /** 바닐라 {@code Item#requiredFeatures()}. */
    public static FeatureFlagSet item(String path) {
        if (path.equals("creaking_spawn_egg")) return WINTER_DROP;
        FeatureFlagSet own = itemField(path);
        return own == WINTER_DROP ? own : block(path);
    }
}

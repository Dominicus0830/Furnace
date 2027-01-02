package net.minecraft.world.entity.npc;

import net.minecraft.core.Holder;

/**
 * 주민 데이터(Mojang 이름 shim, 엔티티 데이터 설계 D4): 종류·직업·레벨. 1.21.5 부터 종류·직업을 등록 손잡이로 쥐는 레코드다.
 * 레벨은 1 아래면 1. 코덱({@code CODEC}·{@code STREAM_CODEC})은 두지 않았다(부르면 없는 멤버).
 */
record VillagerData {

    public static final int MIN_VILLAGER_LEVEL = 1;
    public static final int MAX_VILLAGER_LEVEL = 5;
    /** 바닐라 NEXT_LEVEL_XP_THRESHOLDS: 레벨 1~5 의 시작 경험치. */
    private static final int[] NEXT_LEVEL_XP_THRESHOLDS = {0, 10, 70, 150, 250};

    public VillagerData { level = Math.max(1, level); }

    public VillagerData withType(Holder<VillagerType> type) { return new VillagerData(type, profession, level); }

    public VillagerData withType(net.minecraft.core.HolderGetter.Provider registries, net.minecraft.resources.ResourceKey<VillagerType> type) { return withType(registries.getOrThrow(type)); }

    public VillagerData withProfession(Holder<VillagerProfession> profession) { return new VillagerData(type, profession, level); }

    public VillagerData withProfession(net.minecraft.core.HolderGetter.Provider registries, net.minecraft.resources.ResourceKey<VillagerProfession> profession) {
        return withProfession(registries.getOrThrow(profession));
    }

    public VillagerData withLevel(int level) { return new VillagerData(type, profession, level); }

    /** 바닐라: 그 레벨의 시작 경험치, 레벨업할 수 없으면 0. */
    public static int getMinXpPerLevel(int level) { return canLevelUp(level) ? NEXT_LEVEL_XP_THRESHOLDS[level - 1] : 0; }

    /** 바닐라: 그 레벨의 끝 경험치(다음 레벨 시작), 레벨업할 수 없으면 0. */
    public static int getMaxXpPerLevel(int level) { return canLevelUp(level) ? NEXT_LEVEL_XP_THRESHOLDS[level] : 0; }

    public static boolean canLevelUp(int level) { return level >= MIN_VILLAGER_LEVEL && level < MAX_VILLAGER_LEVEL; }
}

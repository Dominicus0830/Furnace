package net.minecraft.world.entity;

import net.minecraft.util.StringRepresentable;

/**
 * 몹 분류(Mojang 이름 shim — Paper 월드 설정의 몹 수 한도·사라짐 거리 지도가 이 상수를 열쇠로 쓴다). 상수·이름·수치는 바닐라 1.21.1 그대로
 * (Paper 도 같다). 바닐라의 코덱({@code CODEC})은 두지 않았다 — DataFixerUpper 코덱 도우미가 손 shim 에 없다({@link StringRepresentable} 참고).
 */
public enum MobCategory implements StringRepresentable {
    MONSTER("monster", 70, false, false, 128),
    CREATURE("creature", 10, true, true, 128),
    AMBIENT("ambient", 15, true, false, 128),
    AXOLOTLS("axolotls", 5, true, false, 128),
    UNDERGROUND_WATER_CREATURE("underground_water_creature", 5, true, false, 128),
    WATER_CREATURE("water_creature", 5, true, false, 128),
    WATER_AMBIENT("water_ambient", 20, true, false, 64),
    MISC("misc", -1, true, true, 128);

    private final int max;
    private final boolean isFriendly;
    private final boolean isPersistent;
    private final String name;
    private final int noDespawnDistance;
    private final int despawnDistance;

    MobCategory(String name, int max, boolean isFriendly, boolean isPersistent, int despawnDistance) {
        this.noDespawnDistance = 32;
        this.name = name;
        this.max = max;
        this.isFriendly = isFriendly;
        this.isPersistent = isPersistent;
        this.despawnDistance = despawnDistance;
    }

    public String getName() { return name; }

    @Override
    public String getSerializedName() { return name; }

    public int getMaxInstancesPerChunk() { return max; }

    public boolean isFriendly() { return isFriendly; }

    public boolean isPersistent() { return isPersistent; }

    public int getDespawnDistance() { return despawnDistance; }

    public int getNoDespawnDistance() { return noDespawnDistance; }
}

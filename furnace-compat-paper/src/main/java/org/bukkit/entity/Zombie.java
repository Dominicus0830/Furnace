package org.bukkit.entity;

/** 좀비(Paper 1.21.1). 주민 직업 멤버(getVillagerProfession 등)는 Villager.Profession 과 함께 들어온다. */
public interface Zombie extends Monster, Ageable {

    /** Paper: 항상 null(옛 구현). */
    @Deprecated
    Villager.Profession getVillagerProfession();

    /** Paper: 지원 안 함(UnsupportedOperationException). */
    @Deprecated
    void setVillagerProfession(Villager.Profession profession);

    boolean isBaby();

    void setBaby(boolean flag);

    /** 좀비 주민인가. */
    boolean isVillager();

    /** Paper: 지원 안 함(UnsupportedOperationException). */
    void setVillager(boolean flag);

    /** 물속 변환(드라운드로) 중인가. */
    boolean isConverting();

    /** 물속 변환까지 남은 틱(변환 중이 아니면 IllegalStateException). */
    int getConversionTime();

    /** 음수면 변환을 멈추고, 아니면 그 틱으로 시작한다. */
    void setConversionTime(int time);

    boolean isDrowning();

    void startDrowning(int drownedConversionTime);

    void stopDrowning();

    boolean shouldBurnInDay();

    void setShouldBurnInDay(boolean shouldBurnInDay);

    boolean isArmsRaised();

    void setArmsRaised(boolean raised);

    boolean supportsBreakingDoors();

    boolean canBreakDoors();

    void setCanBreakDoors(boolean flag);
}

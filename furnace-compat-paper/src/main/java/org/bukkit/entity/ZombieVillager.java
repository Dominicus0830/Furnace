package org.bukkit.entity;

/** 좀비 주민(Paper 1.21.1). 직업·종류 멤버는 Villager.Profession·Type 과 함께 들어온다. */
public interface ZombieVillager extends Zombie {

    void setVillagerProfession(Villager.Profession profession);

    Villager.Profession getVillagerProfession();

    Villager.Type getVillagerType();

    void setVillagerType(Villager.Type type);


    /** 치료 중인가. */
    @Override
    boolean isConverting();

    /** 치료까지 남은 틱(치료 중이 아니면 IllegalStateException). */
    @Override
    int getConversionTime();

    /** 음수면 치료를 멈추고(힘 효과 지움), 아니면 그 틱으로 치료를 시작한다(소리 냄). */
    @Override
    void setConversionTime(int time);

    /** broadcastEntityEffect 가 거짓이면 치료 소리를 내지 않는다. */
    void setConversionTime(int time, boolean broadcastEntityEffect);

    /** 치료를 시작한 플레이어(없으면 null). */
    org.bukkit.OfflinePlayer getConversionPlayer();

    /** 치료 중일 때만 바꾼다. */
    void setConversionPlayer(org.bukkit.OfflinePlayer conversionPlayer);
}

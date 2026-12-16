package org.bukkit.entity;

public interface PiglinAbstract extends Monster, Ageable {


    boolean isImmuneToZombification();

    void setImmuneToZombification(boolean flag);

    int getConversionTime();

    void setConversionTime(int time);

    boolean isConverting();

    @Deprecated
    boolean isBaby();

    @Deprecated
    void setBaby(boolean flag);
}

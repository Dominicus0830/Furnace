package org.bukkit.entity;

public interface Hoglin extends Animals, Enemy {


    boolean isImmuneToZombification();

    void setImmuneToZombification(boolean flag);

    boolean isAbleToBeHunted();

    void setIsAbleToBeHunted(boolean flag);

    int getConversionTime();

    void setConversionTime(int time);

    boolean isConverting();
}

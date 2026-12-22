package org.bukkit.inventory.meta;

/** 불길한 병의 세기. */
public interface OminousBottleMeta extends ItemMeta {

    boolean hasAmplifier();

    int getAmplifier();

    void setAmplifier(int amplifier);

    @Override
    OminousBottleMeta clone();
}

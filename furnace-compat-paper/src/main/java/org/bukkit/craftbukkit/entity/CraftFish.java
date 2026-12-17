package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftFish 와 같은 자리의 중간 계층(T-264). */
public class CraftFish extends org.bukkit.craftbukkit.entity.CraftWaterMob implements org.bukkit.entity.Fish, io.papermc.paper.entity.PaperBucketable {

    public CraftFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }
}

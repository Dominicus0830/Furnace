package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftFish 와 같은 자리의 중간 계층(T-264). */
public class CraftFish extends org.bukkit.craftbukkit.entity.CraftWaterMob implements org.bukkit.entity.Fish, io.papermc.paper.entity.PaperBucketable {

    public CraftFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftFish(server, entity)}. */
    public CraftFish(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.AbstractFish entity) { super(server, entity); }
}

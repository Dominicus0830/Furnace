package io.papermc.paper.entity;

/** Paper 1.21.1 Bucketable: 양동이로 잡을 수 있는 몹(물고기·아홀로틀·올챙이). */
public interface Bucketable extends org.bukkit.entity.Entity {

    boolean isFromBucket();

    void setFromBucket(boolean fromBucket);

    org.bukkit.inventory.ItemStack getBaseBucketItem();

    org.bukkit.Sound getPickupSound();
}

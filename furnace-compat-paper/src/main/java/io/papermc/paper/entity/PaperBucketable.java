package io.papermc.paper.entity;

/** Paper PaperBucketable: Craft 몹이 양동이 멤버를 상태 손잡이로 넘기는 공통 몸통. */
public interface PaperBucketable extends Bucketable {

    private static org.domi.furnace.api.entity.Entity handle(Object self) { return ((org.bukkit.craftbukkit.entity.CraftEntity) self).furnaceHandle(); }

    @Override
    default boolean isFromBucket() {
        return org.domi.furnace.compat.paper.EntityStates.read(handle(this), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::bucketFromBucket, false, "Bucketable#isFromBucket");
    }

    @Override
    default void setFromBucket(boolean fromBucket) {
        org.domi.furnace.compat.paper.EntityStates.write(handle(this), org.domi.furnace.api.entity.MobState.class, s -> s.setBucketFromBucket(fromBucket), "Bucketable#setFromBucket");
    }

    @Override
    default org.bukkit.inventory.ItemStack getBaseBucketItem() {
        return org.domi.furnace.compat.paper.CompatItems.copyOf(org.domi.furnace.compat.paper.EntityStates.read(handle(this), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::bucketItem, org.domi.furnace.api.item.ItemStack.EMPTY, "Bucketable#getBaseBucketItem"));
    }

    @Override
    default org.bukkit.Sound getPickupSound() {
        String key = org.domi.furnace.compat.paper.EntityStates.read(handle(this), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::bucketPickupSound, "minecraft:item.bucket.fill_fish", "Bucketable#getPickupSound");
        org.bukkit.Sound sound = org.bukkit.Registry.SOUNDS.get(org.bukkit.NamespacedKey.fromString(key));
        if (sound == null) throw new IllegalArgumentException();
        return sound;
    }
}

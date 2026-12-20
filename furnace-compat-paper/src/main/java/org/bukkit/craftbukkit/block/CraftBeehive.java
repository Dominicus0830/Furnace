package org.bukkit.craftbukkit.block;

import org.bukkit.Location;
import org.domi.furnace.compat.paper.Compat;

/** Paper CraftBeehive: 벌집 블록 상태. 꽃 위치는 사본 NBT(flower_pos int[3])에서, 진정 상태는 서버 값(모닥불 연기). */
public class CraftBeehive extends CraftBlockEntityState implements org.bukkit.block.Beehive {

    private static final String FLOWER = "flower_pos";
    private static final String BEES = "bees", MAX = "Bukkit.MaxEntities";
    /** 서버 BeehiveBlockEntity.IGNORED_BEE_TAGS 와 같다(벌을 담을 때 지우는 엔티티 태그). */
    private static final java.util.List<String> IGNORED_BEE_TAGS = java.util.List.of("Air", "ArmorDropChances", "ArmorItems", "Brain", "CanPickUpLoot", "DeathTime",
            "FallDistance", "FallFlying", "Fire", "HandDropChances", "HandItems", "HurtByTimestamp", "HurtTime", "LeftHanded", "Motion", "NoGravity", "OnGround",
            "PortalCooldown", "Pos", "Rotation", "SleepingX", "SleepingY", "SleepingZ", "CannotEnterHiveTicks", "TicksSincePollination",
            "CropsGrownSincePollination", "hive_pos", "Passengers", "leash", "UUID");

    public CraftBeehive(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override
    public Location getFlower() {
        int[] a = snapshotNbt().getIntArray(FLOWER);
        if (a.length != 3) return null;
        return new Location(isPlaced() ? getWorld() : null, a[0], a[1], a[2]);
    }

    @Override
    public void setFlower(Location location) {
        if (location != null && isPlaced() && !getWorld().equals(location.getWorld())) throw new IllegalArgumentException("Flower must be in same world");
        if (location == null) snapshotNbt().remove(FLOWER);
        else snapshotNbt().putIntArray(FLOWER, new int[] {location.getBlockX(), location.getBlockY(), location.getBlockZ()});
    }

    @Override
    public boolean isSedated() {
        if (!isPlaced()) return false;
        return Compat.furnace().world(dimension()).beehiveSedatedNow(position()).orElse(false);
    }

    @Override
    public boolean isFull() { return getEntityCount() == getMaxEntities(); }

    @Override
    public int getEntityCount() { return snapshotNbt().getList(BEES).size(); }

    @Override
    public int getMaxEntities() { return snapshotNbt().contains(MAX) ? snapshotNbt().getInt(MAX) : 3; }

    @Override
    public void setMaxEntities(int max) {
        com.google.common.base.Preconditions.checkArgument(max > 0, "Max bees must be more than 0");
        snapshotNbt().putInt(MAX, max);
    }

    @Override
    public java.util.List<org.bukkit.entity.Bee> releaseEntities() {
        java.util.List<org.bukkit.entity.Bee> out = new java.util.ArrayList<>();
        if (!isPlaced()) return out;
        var w = Compat.furnace().world(dimension());
        for (java.util.UUID id : w.beehiveReleaseNow(position()).orElse(java.util.List.of())) {
            if (Compat.entityByUuid(w, id) instanceof org.bukkit.entity.Bee bee) out.add(bee);
        }
        return out;
    }

    @Override
    public void addEntity(org.bukkit.entity.Bee entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "Entity must not be null");
        if (getEntityCount() >= getMaxEntities()) return;   // Paper addOccupant: 한도 안일 때만
        var handle = ((org.bukkit.craftbukkit.entity.CraftEntity) entity).furnaceHandle();
        var saved = org.domi.furnace.api.Furnace.server().internals().chunks().entitySaveAsPassengerNow(handle);
        org.domi.furnace.api.nbt.NbtCompound data = saved == null ? new org.domi.furnace.api.nbt.NbtCompound() : saved.copy();
        for (String k : IGNORED_BEE_TAGS) data.remove(k);
        var occupant = new org.domi.furnace.api.nbt.NbtCompound();
        occupant.putCompound("entity_data", data);
        occupant.putInt("ticks_in_hive", 0);
        occupant.putInt("min_ticks_in_hive", data.getBoolean("HasNectar") ? 2400 : 600);
        var list = snapshotNbt().getList(BEES);
        list.add(occupant);
        snapshotNbt().putList(BEES, list);
        // Paper(러너 실측): 사본에 담아도 벌은 바로 월드에서 사라진다(discard(ENTER_BLOCK)). 소리·게임 이벤트는 level 이 있을 때만이라 사본에는 없다.
        org.domi.furnace.api.Furnace.server().internals().chunks().entityRemoveNow(handle, "DISCARDED", "ENTER_BLOCK");
    }

    @Override
    public void clearEntities() { snapshotNbt().putList(BEES, new org.domi.furnace.api.nbt.NbtList()); }
}

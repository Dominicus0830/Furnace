package org.bukkit.craftbukkit.entity;

import net.minecraft.nbt.CompoundTag;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;

/** Paper CraftEntitySnapshot: 엔티티의 저장 NBT 와 종류를 들고 있다가 새 엔티티를 만든다. */
public class CraftEntitySnapshot implements EntitySnapshot {

    private final CompoundTag data;
    private final EntityType type;

    private CraftEntitySnapshot(CompoundTag data, EntityType type) {
        this.data = data;
        this.type = type;
    }

    @Override
    public EntityType getEntityType() { return type; }

    @Override
    public Entity createEntity(World world) {
        net.minecraft.world.entity.Entity internal = createInternal(world);
        return internal.getBukkitEntity();
    }

    @Override
    public Entity createEntity(Location location) {
        com.google.common.base.Preconditions.checkArgument(location.getWorld() != null, "Location has no world");
        net.minecraft.world.entity.Entity internal = createInternal(location.getWorld());
        internal.setPos(location.getX(), location.getY(), location.getZ());
        // Paper World#addEntity(entity): 스폰 이유 CUSTOM 으로 승객과 함께 넣는다(막 만든 엔티티라 이미 월드에 있는지 검사는 항상 통과).
        ((CraftWorld) location.getWorld()).getHandle().addFreshEntityWithPassengers(internal, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM);
        return internal.getBukkitEntity();
    }

    @Override
    public String getAsString() { return data.toString(); }

    private net.minecraft.world.entity.Entity createInternal(World world) {
        net.minecraft.server.level.ServerLevel level = ((CraftWorld) world).getHandle();
        net.minecraft.world.entity.Entity internal = net.minecraft.world.entity.EntityType.loadEntityRecursive(data, level, net.minecraft.world.entity.EntitySpawnReason.LOAD, java.util.function.Function.identity());
        if (internal == null) { // 일부 엔티티(낚시찌·플레이어 등)는 loadEntityRecursive 로 못 만든다
            internal = net.minecraft.world.entity.EntityType.furnaceBy(data).orElse(null) instanceof net.minecraft.world.entity.EntityType<?> t ? t.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD) : null;
        }
        com.google.common.base.Preconditions.checkArgument(internal != null, "Error creating new entity.");
        internal.furnaceLoad(data);
        return internal;
    }

    public CompoundTag getData() { return data; }

    public static CraftEntitySnapshot create(CraftEntity entity) {
        CompoundTag tag = new CompoundTag();
        if (!entity.getHandle().furnaceSaveAsPassenger(tag)) return null;
        return new CraftEntitySnapshot(tag, entity.getType());
    }

    public static CraftEntitySnapshot create(CompoundTag tag, EntityType type) {
        if (tag == null || tag.isEmpty() || type == null) return null;
        return new CraftEntitySnapshot(tag, type);
    }

    public static CraftEntitySnapshot create(CompoundTag tag) {
        EntityType type = net.minecraft.world.entity.EntityType.furnaceBy(tag).map(t -> EntityType.fromKey(net.minecraft.world.entity.EntityType.getKey(t).toString())).orElse(null);
        return create(tag, type);
    }
}

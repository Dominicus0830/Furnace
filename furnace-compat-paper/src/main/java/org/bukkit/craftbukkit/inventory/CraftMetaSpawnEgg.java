// Paper 1.21.1 CraftMetaSpawnEgg — 생성할 엔티티의 NBT 는 minecraft:entity_data(저장은 "unhandled" 로).
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.SpawnEggMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;
import org.domi.furnace.compat.paper.SpawnerEntries;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaSpawnEgg extends CraftMetaItem implements SpawnEggMeta {

    CraftMetaSpawnEgg(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.SPAWN_EGG; }

    static final String COMPONENT = "minecraft:entity_data";

    private NbtCompound entityData() {
        String raw = work.components().get(COMPONENT);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : null;
    }

    @Override
    public EntityType getSpawnedType() { throw new UnsupportedOperationException("Must check item type to get spawned type"); }

    @Override
    public void setSpawnedType(EntityType type) { throw new UnsupportedOperationException("Must change item type to set spawned type"); }

    @Override
    public EntitySnapshot getSpawnedEntity() { return SpawnerEntries.snapshot(entityData()); }

    @Override
    public void setSpawnedEntity(EntitySnapshot snapshot) {
        Preconditions.checkArgument(snapshot.getEntityType().isSpawnable(), "Entity is not spawnable");
        setComponent(COMPONENT, Snbt.write(SpawnerEntries.entityTag(snapshot)));
    }

    @Override
    public EntityType getCustomSpawnedType() {
        NbtCompound c = entityData();
        if (c == null) return null;
        String id = c.getString("id");
        int colon = id.indexOf(':');
        if (colon >= 0 && !id.substring(0, colon).equals("minecraft")) return null;
        return EntityType.fromName(id.substring(colon + 1));
    }

    @Override
    public void setCustomSpawnedType(EntityType type) {
        NbtCompound c = entityData();
        if (type == null) {
            if (c == null) return;
            c.remove("id");
        } else {
            if (c == null) c = new NbtCompound();
            c.putString("id", type.getKey().toString());
        }
        if (c.isEmpty()) clearComponent(COMPONENT);
        else setComponent(COMPONENT, Snbt.write(c));
    }

    @Override
    public CraftMetaSpawnEgg clone() { return (CraftMetaSpawnEgg) super.clone(); }
}

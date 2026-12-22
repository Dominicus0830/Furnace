// Paper 1.21.1 CraftMetaBlockState — 블록 엔티티 값은 minecraft:block_entity_data 와 블록 엔티티 컴포넌트(container·lock·bees …)에 있다.
// getBlockState 는 그 둘을 놓이지 않은 블록 상태의 NBT 사본에 싣고, setBlockState 는 바닐라 BlockEntity#collectComponents 처럼 다시 나눈다.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.block.CraftBlockEntityState;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaBlockState extends CraftMetaItem implements BlockStateMeta {

    static final String DATA = "minecraft:block_entity_data";
    static final String CONTAINER = "minecraft:container";
    static final String LOCK = "minecraft:lock";
    static final String LOOT = "minecraft:container_loot";
    static final String BEES = "minecraft:bees";
    static final String SHERDS = "minecraft:pot_decorations";
    private static final List<String> COMPONENTS = List.of(DATA, CONTAINER, LOCK, LOOT, BEES, SHERDS);

    CraftMetaBlockState(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.BLOCK_STATE; }

    private Material material() { return Material.matchMaterial(work.type()); }

    /** 이 재료의 빈 블록 상태(놓이지 않은 것). */
    private BlockState fresh() { return org.bukkit.craftbukkit.block.data.CraftBlockData.newData(material(), null).createBlockState(); }

    @Override
    public boolean hasBlockState() {
        for (String id : COMPONENTS) if (work.components().containsKey(id)) return true;
        return false;
    }

    @Override
    public void clearBlockState() {
        for (String id : COMPONENTS) clearComponent(id);
    }

    private Object component(String id) {
        String raw = work.components().get(id);
        return raw == null ? null : Snbt.parse(raw);
    }

    @Override
    public CraftBlockEntityState getBlockState() {
        BlockState state = fresh();
        if (!(state instanceof CraftBlockEntityState tile)) throw new IllegalStateException("not a block entity: " + work.type());
        NbtCompound tag = component(DATA) instanceof NbtCompound d ? d.copy() : new NbtCompound();
        tag.remove("id");
        if (component(CONTAINER) instanceof NbtList slots) {
            if (work.type().equals("minecraft:decorated_pot")) {
                for (Object o : slots.values()) if (o instanceof NbtCompound s) tag.putCompound("item", s.getCompound("item").copy());
            } else {
                NbtList items = new NbtList();
                for (Object o : slots.values()) {
                    if (!(o instanceof NbtCompound s)) continue;
                    NbtCompound item = s.getCompound("item").copy();
                    item.putByte("Slot", (byte) s.getInt("slot"));
                    items.add(item);
                }
                tag.putList("Items", items);
            }
        }
        if (component(LOCK) instanceof String lock) tag.putString("Lock", lock);
        if (component(LOOT) instanceof NbtCompound loot) {
            tag.putString("LootTable", loot.getString("loot_table"));
            if (loot.contains("seed")) tag.putLong("LootTableSeed", loot.getLong("seed"));
        }
        if (component(BEES) instanceof NbtList bees) tag.putList("bees", bees);
        if (component(SHERDS) instanceof NbtList sherds) tag.putList("sherds", sherds);
        org.domi.furnace.api.text.Text name = work.get(org.domi.furnace.api.item.ItemComponents.CUSTOM_NAME);
        if (name != null) tag.putString("CustomName", name.toJson());
        tile.furnaceLoadNbt(tag);
        return tile;
    }

    @Override
    public void setBlockState(BlockState blockState) {
        Preconditions.checkArgument(blockState != null, "blockState must not be null");
        Preconditions.checkArgument(blockState.getClass() == fresh().getClass() && blockState instanceof CraftBlockEntityState,
                "Invalid blockState for %s", material());
        NbtCompound tag = ((CraftBlockEntityState) blockState).furnaceSnapshotCopy();
        clearBlockState();
        String id = tag.contains("id") ? tag.getString("id") : null;
        for (String k : List.of("id", "x", "y", "z", "components")) tag.remove(k);

        NbtList slots = new NbtList();
        if (work.type().equals("minecraft:decorated_pot")) {
            if (tag.contains("item")) slots.add(new NbtCompound().putInt("slot", 0).putCompound("item", tag.getCompound("item")));
            tag.remove("item");
        } else if (takesContainer() && tag.get("Items") instanceof NbtList items) {
            for (Object o : items.values()) {
                if (!(o instanceof NbtCompound i)) continue;
                NbtCompound item = i.copy();
                item.remove("Slot");
                slots.add(new NbtCompound().putInt("slot", i.getByte("Slot") & 255).putCompound("item", item));
            }
            tag.remove("Items");
        }
        if (slots.size() > 0) setComponent(CONTAINER, Snbt.write(slots));
        if (tag.get("Lock") instanceof String lock && !lock.isEmpty()) setComponent(LOCK, Snbt.write(lock));
        tag.remove("Lock");
        if (tag.get("LootTable") instanceof String table) {
            NbtCompound loot = new NbtCompound().putString("loot_table", table);
            if (tag.contains("LootTableSeed")) loot.putLong("seed", tag.getLong("LootTableSeed"));
            setComponent(LOOT, Snbt.write(loot));
        }
        tag.remove("LootTable");
        tag.remove("LootTableSeed");
        if (tag.get("bees") instanceof NbtList bees && bees.size() > 0) setComponent(BEES, Snbt.write(bees));
        tag.remove("bees");
        if (tag.get("sherds") instanceof NbtList sherds) setComponent(SHERDS, Snbt.write(sherds));
        tag.remove("sherds");
        if (tag.get("CustomName") instanceof String json) {
            work = work.with(org.domi.furnace.api.item.ItemComponents.CUSTOM_NAME,
                    org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json));
        }
        tag.remove("CustomName");
        if (!tag.isEmpty() && id != null) setComponent(DATA, Snbt.write(tag.putString("id", id)));
    }

    /** 바닐라에서 Items 를 container 컴포넌트로 옮기는 블록 엔티티인가(조각 책장·주크박스 등은 block_entity_data 에 둔다). */
    private boolean takesContainer() {
        String t = work.type();
        return !t.equals("minecraft:chiseled_bookshelf");
    }

    /** 다른 재료의 아이템에 붙이면 블록 값은 따라가지 않는다(Paper). */
    @Override
    ItemStack finishApply(ItemStack r) {
        if (r.type().equals(work.type())) return r;
        if (COMPONENTS.stream().noneMatch(r.components()::containsKey)) return r;
        java.util.Map<String, String> rest = new java.util.LinkedHashMap<>(r.components());
        COMPONENTS.forEach(rest::remove);
        return new ItemStack(r.type(), r.amount(), rest, r.removedComponents());
    }

    @Override
    public CraftMetaBlockState clone() { return (CraftMetaBlockState) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) { out.put("blockMaterial", material().name()); }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("blockMaterial") instanceof String name && Material.getMaterial(name) != null) {
            work = new ItemStack(Material.getMaterial(name).getKey().toString(), 1, work.components(), work.removedComponents());
        }
    }
}

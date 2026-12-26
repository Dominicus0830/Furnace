// 블록 엔티티 NBT 의 Items 목록({Slot, id, Count, tag}) ↔ Furnace API 아이템. 태그는 모르는 칸까지 그대로 옮긴다. 블록 상태의 사본 인벤토리(getSnapshotInventory)가 쓴다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;

public final class ItemNbtCodec {

    private ItemNbtCodec() {}

    /** Items 목록 → 칸 size 개(없는 칸·이상한 항목은 EMPTY — 바닐라 loadAllItems 처럼 그 칸만 건너뛴다). */
    public static List<ItemStack> readItems(NbtCompound blockEntity, int size) {
        List<ItemStack> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) out.add(ItemStack.EMPTY);
        for (Object o : blockEntity.getList("Items").values()) {
            if (!(o instanceof NbtCompound e)) continue;
            int slot = e.getByte("Slot") & 0xFF;
            if (slot >= size) continue;
            try {
                ItemStack s = read(e);
                if (s != null) out.set(slot, s);
            } catch (RuntimeException bad) {
                // 이상한 항목은 그 칸만 건너뛴다
            }
        }
        return out;
    }

    /** 칸 → Items 목록(비지 않은 칸만, 칸 번호 순 — ContainerHelper.saveAllItems). */
    public static NbtList writeItems(List<ItemStack> slots) {
        NbtList list = new NbtList();
        for (int i = 0; i < slots.size(); i++) {
            ItemStack s = slots.get(i);
            if (s == null || s.isEmpty()) continue;
            NbtCompound e = write(s);
            e.putByte("Slot", (byte) i);
            list.add(e);
        }
        return list;
    }

    /** 독서대 저장 꼴의 Book 항목 — 없거나 이상하면 EMPTY(바닐라 load 처럼 그 책만 없는 것으로). */
    public static ItemStack readBook(NbtCompound blockEntity) { return readOne(blockEntity, "Book"); }

    /** 주크박스 저장 꼴의 RecordItem — 없거나 이상하면 EMPTY. */
    public static ItemStack readRecord(NbtCompound blockEntity) { return readOne(blockEntity, "RecordItem"); }

    /** RecordItem 을 쓴다(빈 스택이면 지운다 — 바닐라 saveAdditional 은 비면 쓰지 않는다). */
    public static void writeRecord(NbtCompound blockEntity, ItemStack s) { writeOne(blockEntity, "RecordItem", s); }

    /** 아이템 하나짜리 항목 key — 없거나 이상하면 EMPTY. */
    public static ItemStack readOne(NbtCompound blockEntity, String key) {
        if (!blockEntity.contains(key)) return ItemStack.EMPTY;
        try {
            ItemStack s = read(blockEntity.getCompound(key));
            return s == null ? ItemStack.EMPTY : s;
        } catch (RuntimeException bad) {
            return ItemStack.EMPTY;
        }
    }

    /** 아이템 하나짜리 항목 key 를 쓴다(빈 스택이면 지운다). */
    public static void writeOne(NbtCompound blockEntity, String key, ItemStack s) {
        if (s == null || s.isEmpty()) blockEntity.remove(key);
        else blockEntity.putCompound(key, write(s));
    }

    /** 항목 하나(바닐라 ItemStack.of) — 아이템이 없으면 null. */
    static ItemStack read(NbtCompound e) {
        String id = e.getString("id");
        int count = e.getByte("Count");
        if (id.isEmpty() || count <= 0) return null;
        if (id.indexOf(':') < 0) id = "minecraft:" + id;
        if ("minecraft:air".equals(id)) return null;
        ItemTag tag = e.get("tag") instanceof NbtCompound t ? ItemTags.write(net.minecraft.nbt.CompoundTag.fromFurnace(t)) : ItemTag.NONE;
        return new ItemStack(id, count, tag);
    }

    /** 항목 하나(바닐라 ItemStack.save — 태그가 없으면 tag 를 쓰지 않는다). */
    static NbtCompound write(ItemStack s) {
        NbtCompound e = new NbtCompound();
        e.putString("id", s.type());
        e.putByte("Count", (byte) s.amount());
        if (s.tag().present()) e.putCompound("tag", s.tag().nbt());
        return e;
    }

    /** Paper PaperSharedSpawnerLogic#setSpawnedItem 의 엔티티 태그 {id:"minecraft:item", Item:{…}} — null·공기는 거절. */
    public static NbtCompound spawnedItemEntity(org.bukkit.inventory.ItemStack item) {
        if (item == null || item.getType().isAir()) throw new IllegalArgumentException("spawners cannot spawn air");
        NbtCompound tag = new NbtCompound();
        tag.putString("id", "minecraft:item");
        tag.putCompound("Item", write(CompatItems.toFurnace(item)));
        return tag;
    }
}

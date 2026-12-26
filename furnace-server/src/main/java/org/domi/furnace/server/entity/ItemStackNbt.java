// 아이템 스택 ↔ 저장 NBT({id, Count, tag}) — 바닐라 1.20.1 ItemStack.save/of(load). 인벤토리·용기·엔티티 저장이 모두 이것을 쓴다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemStackText;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.item.ItemStack")
public final class ItemStackNbt {
    private ItemStackNbt() { }

    /** 새 태그에 쓴다. 빈 스택은 빈 태그. */
    public static NbtCompound write(ItemStack s) { return write(s, new NbtCompound()); }

    /** 바닐라 save(tag): into 에 id·Count·tag 를 쓴다(Slot 같은 다른 키는 그대로). 빈 스택이면 아무것도 쓰지 않는다. */
    public static NbtCompound write(ItemStack s, NbtCompound into) {
        if (s == null || s.isEmpty()) return into;
        into.putString("id", ItemTools.itemName(s));
        into.putByte("Count", (byte) s.count());
        if (s.tag().present()) into.putCompound("tag", s.tag().copy());
        return into;
    }

    /** 바닐라 of(tag). 모르는 아이템·개수 0 이하는 빈 스택. 태그는 복사하므로 it 을 계속 고쳐도 된다. */
    public static ItemStack read(NbtCompound it) {
        if (it == null) return ItemStack.EMPTY;
        ResourceId name = ResourceId.tryParse(it.getString("id"));
        Integer id = name == null ? null : ItemContext.id("minecraft:item", name.toString());
        int count = it.getByte("Count");
        if (id == null || id <= 0 || count <= 0) return ItemStack.EMPTY;
        ItemStack s = new ItemStack(id, count);
        if (!(it.tags().get("tag") instanceof NbtCompound tag)) return s;
        NbtCompound c = tag.copy();
        ItemStackText.convertLegacyText(c);
        return s.withTag(c);
    }
}

// 아이템 태그 값(ItemTag)과 메타가 읽고 쓰는 가변 태그(CompoundTag) 사이.
package org.domi.furnace.compat.paper;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.nbt.CompoundTag;
import org.domi.furnace.api.item.ItemTag;

public final class ItemTags {

    private record Entry(ItemTag tag, CompoundTag read) {}

    /** 최근에 푼 태그. 같은 아이템의 메타를 되풀이해 묻는 플러그인이 많아 SNBT 를 매번 풀지 않는다(칸 수가 정해져 있어 자라지 않는다). */
    private static final AtomicReferenceArray<Entry> RECENT = new AtomicReferenceArray<>(256);

    private ItemTags() {}

    /** 태그를 푼 묶음 — 여럿이 나눠 갖는 읽기 전용이다. 고치거나 들고 있으려면 사본을 만든다. */
    public static CompoundTag read(ItemTag tag) {
        int slot = System.identityHashCode(tag) & 255;
        Entry known = RECENT.get(slot);
        if (known != null && known.tag == tag) return known.read;
        CompoundTag read = CompoundTag.fromFurnace(tag.nbt());
        RECENT.set(slot, new Entry(tag, read));
        return read;
    }

    /** 메타라고 할 내용이 있는가(CraftItemStack#hasItemMeta): 닳았거나 내구도 말고 다른 칸이 있다. */
    public static boolean hasMeta(ItemTag tag) {
        if (!tag.present()) return false;
        CompoundTag read = read(tag);
        return read.contains("Damage") ? read.size() > 1 || read.getInt("Damage") > 0 : !read.isEmpty();
    }

    /** 태그에 적힌 내구도(없으면 0). */
    public static int damage(ItemTag tag) { return tag.present() ? read(tag).getInt("Damage") : 0; }

    /** 묶음 → 태그 값. 닳지 않은 내구도(Damage 0)는 태그에 적지 않는다({@link ItemTag} 규칙). */
    public static ItemTag write(CompoundTag tag) {
        var nbt = tag.furnace();
        if (nbt.contains("Damage") && nbt.getInt("Damage") == 0) nbt.remove("Damage");
        return nbt.isEmpty() ? ItemTag.NONE : ItemTag.of(nbt);
    }
}

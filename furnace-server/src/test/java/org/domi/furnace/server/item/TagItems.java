// 시험 도우미: 아이템 태그를 SNBT 로 적고 읽는다.
package org.domi.furnace.server.item;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class TagItems {

    private TagItems() {}

    public static NbtCompound nbt(String snbt) { return (NbtCompound) Snbt.parse(snbt); }

    /** "{…}" 로 적은 아이템 태그. */
    public static ItemTag tag(String snbt) { return ItemTag.of(nbt(snbt)); }

    /** 있던 태그 위에 snbt 의 열쇠를 덮어 쓴 스택(겉 단계만). */
    public static ItemStack with(ItemStack s, String snbt) {
        return s.edit(t -> nbt(snbt).tags().forEach(t::put));
    }

    /** 태그 값의 SNBT(없으면 null). 단계는 점으로: "display.Name". */
    public static String at(ItemStack s, String path) {
        Object v = s.tag().nbt();
        for (String k : path.split("\\.")) v = v instanceof NbtCompound c ? c.tags().get(k) : null;
        return v == null ? null : Snbt.write(v);
    }
}

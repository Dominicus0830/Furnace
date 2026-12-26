package org.domi.furnace.server.entity;

import java.util.function.Consumer;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemProps;
import org.domi.furnace.server.item.ItemTag;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtList;

/**
 * 아이템 스택: 아이템 레지스트리 id, 개수, NBT(바닐라 1.20.1 ItemStack). 불변.
 *
 * <p>내구도 있는 아이템은 바닐라 생성자처럼 태그가 없으면 {Damage:0} 을 단다. 그래서 갓 만든 검과 복사한 검이 같은 아이템으로 겹친다.
 */
@org.domi.furnace.server.VanillaPort("net.minecraft.world.item.ItemStack")
public record ItemStack(int itemId, int count, ItemTag tag) {

    public static final ItemStack EMPTY = new ItemStack(0, 0, ItemTag.NONE);

    public ItemStack {
        if (tag == null) tag = ItemTag.NONE;
        if (!tag.present() && itemId > 0 && ItemProps.of(itemId).depletable()) tag = ItemTag.UNDAMAGED;
    }

    public ItemStack(int itemId, int count) { this(itemId, count, ItemTag.NONE); }

    public boolean isEmpty() {
        return itemId == 0 || count <= 0;
    }

    public ItemStack withCount(int n) { return n <= 0 ? EMPTY : new ItemStack(itemId, n, tag); }

    /** 바닐라 isSameItemSameTags. 태그 없음과 빈 태그는 다르다. */
    public boolean sameItemSameTags(ItemStack o) { return itemId == o.itemId && tag.equals(o.tag); }

    /**
     * 바닐라 setTag(Paper): 태그를 통째로 바꾼 스택. 내구도 있는 아이템이면 Damage 를 0 이상의 int 로 맞추고, 인챈트 목록은 id 순으로 둔다.
     * nbt 는 가져가 굳힌다(부른 쪽은 더 고칠 수 없다). 이미 굳은 태그면 복사해서 쓴다.
     */
    public ItemStack withTag(NbtCompound nbt) {
        if (nbt == null) return new ItemStack(itemId, count, ItemTag.NONE);
        if (nbt.isFrozen()) nbt = nbt.copy();
        if (itemId > 0 && ItemProps.of(itemId).depletable()) nbt.putInt("Damage", Math.max(0, nbt.getInt("Damage")));
        ItemTag.sortEnchantments(nbt);
        if (nbt.contains("SkullOwner") && isPlayerHead()) dropBlankSkin(nbt);
        return new ItemStack(itemId, count, ItemTag.of(nbt));
    }

    private boolean isPlayerHead() { return "minecraft:player_head".equals(ItemContext.name("minecraft:item", itemId)); }

    /** Paper PlayerHeadItem.verifyTagAfterLoad: 서명 없이 값이 빈 스킨이 든 머리 주인은 지운다. */
    private static void dropBlankSkin(NbtCompound nbt) {
        if (nbt.contains("SkullOwner", 8) && !nbt.getString("SkullOwner").isBlank()) return;
        NbtList textures = nbt.getCompound("SkullOwner").getCompound("Properties").getList("textures");
        for (int i = 0; i < textures.size(); i++) {
            if (textures.get(i) instanceof NbtCompound t && !t.contains("Signature", 8) && t.getString("Value").trim().isEmpty()) {
                nbt.remove("SkullOwner");
                return;
            }
        }
    }

    /** getOrCreateTag 를 고친 스택: 태그 복사본(없으면 빈 태그)을 edit 가 고친다. 고친 뒤 비어도 빈 태그로 남는다(바닐라와 같다). */
    public ItemStack edit(Consumer<NbtCompound> edit) {
        NbtCompound c = tag.copyOrNew();
        edit.accept(c);
        return new ItemStack(itemId, count, ItemTag.of(c));
    }

    /** 바닐라 removeTagKey: 그 키를 지우고, 남은 것이 없으면 태그 자체를 없앤다. */
    public ItemStack withoutTagKey(String key) {
        if (!tag.contains(key)) return this;
        NbtCompound c = tag.copy();
        c.remove(key);
        return new ItemStack(itemId, count, c.isEmpty() ? ItemTag.NONE : ItemTag.of(c));
    }
}

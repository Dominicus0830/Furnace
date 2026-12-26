// 전리품이 만드는 아이템 스택(바닐라 ItemStack 의 전리품 쪽 부분) — 아이템 이름, 개수, 고칠 수 있는 NBT 태그.
package org.domi.furnace.server.loot;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.item.ItemProps;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.item.ItemStack")
public final class LootStack {

    public static final String AIR = "minecraft:air";

    private final String item;
    private int count;
    private NbtCompound tag;

    public LootStack(String item, int count) { this(item, count, null); }

    /** tag 는 그대로 가진다(전리품 함수가 고친다). null 이면 태그 없음. */
    public LootStack(String item, int count, NbtCompound tag) {
        this.item = item;
        this.count = count;
        this.tag = tag;
        // 바닐라 ItemStack 생성자: 내구도가 있는 아이템은 늘 Damage 를 갖는다
        if (props().depletable()) setDamage(damage());
    }

    public static LootStack empty() { return new LootStack(AIR, 0); }

    public String item() { return item; }

    public boolean is(String other) { return item.equals(other); }

    public int count() { return isEmpty() ? 0 : count; }

    public boolean isEmpty() { return item.equals(AIR) || count <= 0; }

    public void setCount(int c) { count = c; }

    public void grow(int n) { setCount(count + n); }

    public void limitSize(int max) { if (!isEmpty() && count > max) setCount(max); }

    /** 태그(없으면 null). 고치면 이 스택이 바뀐다. */
    public NbtCompound tag() { return tag; }

    /** 바닐라 getOrCreateTag. */
    public NbtCompound getOrCreateTag() {
        if (tag == null) tag = new NbtCompound();
        return tag;
    }

    public void setTag(NbtCompound t) { tag = t; }

    /** 바닐라 removeTagKey: 태그가 비면 태그도 없앤다. */
    public void removeTagKey(String key) {
        if (tag == null) return;
        tag.remove(key);
        if (tag.isEmpty()) tag = null;
    }

    public LootStack copy() { return isEmpty() ? empty() : new LootStack(item, count, tag == null ? null : tag.copy()); }

    public LootStack copyWithCount(int n) {
        if (isEmpty()) return empty();
        LootStack c = copy();
        c.setCount(n);
        return c;
    }

    /** 바닐라 split: min(n, count)개를 떼어 낸 복사본을 돌려준다. */
    public LootStack split(int n) {
        int k = Math.min(n, count());
        LootStack c = copyWithCount(k);
        if (!isEmpty()) count -= k;
        return c;
    }

    /** 다른 아이템으로 바꾼 복사본(바닐라 태그는 유지). */
    public LootStack transmute(String newItem) {
        if (isEmpty()) return empty();
        return new LootStack(newItem, count, tag == null ? null : tag.copy());
    }

    private ItemProps.Props props() { return ItemProps.of(item); }

    public int maxStackSize() { return props().maxStackSize(); }

    /** 바닐라 isDamageableItem: 내구도가 있고 Unbreakable 이 아니다. */
    public boolean isDamageable() { return props().depletable() && (tag == null || !tag.getBoolean("Unbreakable")); }

    public int maxDamage() { return props().maxDamage(); }

    public int damage() { return tag == null ? 0 : tag.getInt("Damage"); }

    /** 바닐라 setDamageValue: 0 아래로만 자른다. */
    public void setDamage(int d) { getOrCreateTag().putInt("Damage", Math.max(0, d)); }

    @Override
    public String toString() { return count + " " + item + (tag == null ? "" : " " + tag.tags()); }
}

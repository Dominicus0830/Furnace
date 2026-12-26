// 꾸러미에 든 아이템(바닐라 1.20.1 BundleItem): 태그의 "Items" 목록, 맨 앞이 마지막에 넣은 것.
package org.domi.furnace.server.item;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.ItemStackNbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort("net.minecraft.world.item.BundleItem")
public final class BundleItems {
    private BundleItems() {}

    public static final int MAX_WEIGHT = 64;

    private static boolean isBundle(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:bundle"); }

    /** getContents: 든 스택들. */
    public static List<ItemStack> contents(ItemStack bundle) {
        NbtList l = bundle.tag().getList("Items", NbtIo.TAG_COMPOUND);
        List<ItemStack> out = new ArrayList<>(l.size());
        for (int i = 0; i < l.size(); i++) out.add(ItemStackNbt.read(l.getCompound(i)));
        return out;
    }

    /** getContentWeight. */
    public static int contentWeight(ItemStack bundle) {
        int sum = 0;
        for (ItemStack s : contents(bundle)) sum += weight(s) * s.count();
        return sum;
    }

    /** getWeight: 꾸러미는 4 + 그 안의 무게, 벌이 든 벌집은 64, 그 밖은 64 / 최대 개수. */
    public static int weight(ItemStack s) {
        String n = ItemTools.itemName(s);
        if (n.equals("minecraft:bundle")) return 4 + contentWeight(s);
        if (n.equals("minecraft:beehive") || n.equals("minecraft:bee_nest")) {
            NbtCompound be = ItemTools.blockEntityTag(s);
            if (be != null && be.getList("Bees", NbtIo.TAG_COMPOUND).size() > 0) return 64;
        }
        return 64 / ItemStackCodecs.maxStackSize(s);
    }

    /** 넣은 결과: 꾸러미와 들어간 개수. */
    public record Added(ItemStack bundle, int count) {}

    /** Item.canFitInsideContainerItems: 셜커 상자는 넣을 수 없다. */
    public static boolean fits(ItemStack s) { return !ItemTools.itemName(s).endsWith("shulker_box"); }

    /** add(bundle, stack): 들어가는 만큼 넣는다. 같은 아이템이 있으면 합쳐 맨 앞으로 옮긴다(꾸러미끼리는 합치지 않는다). */
    public static Added add(ItemStack bundle, ItemStack stack) {
        if (stack.isEmpty() || !fits(stack)) return new Added(bundle, 0);
        // 바닐라는 자리가 없어도 먼저 빈 "Items" 를 만들어 둔다
        ItemStack base = bundle.tag().contains("Items") ? bundle : bundle.edit(t -> t.putList("Items", new NbtList(NbtIo.TAG_END)));
        int n = Math.min(stack.count(), (MAX_WEIGHT - contentWeight(base)) / weight(stack));
        if (n <= 0) return new Added(base, 0);
        ItemStack out = base.edit(t -> {
            NbtList items = t.getList("Items", NbtIo.TAG_COMPOUND);
            NbtList next = new NbtList(NbtIo.TAG_COMPOUND);
            int same = matching(items, stack);
            if (same >= 0) {
                NbtCompound e = items.getCompound(same);
                ItemStack old = ItemStackNbt.read(e);
                next.add(ItemStackNbt.write(old.withCount(old.count() + n), e));
            } else {
                next.add(ItemStackNbt.write(stack.withCount(n)));
            }
            for (int i = 0; i < items.size(); i++) if (i != same) next.add(items.get(i));
            t.putList("Items", next);
        });
        return new Added(out, n);
    }

    /** getMatchingItem. */
    private static int matching(NbtList items, ItemStack stack) {
        if (isBundle(stack)) return -1;
        for (int i = 0; i < items.size(); i++) if (ItemStackNbt.read(items.getCompound(i)).sameItemSameTags(stack)) return i;
        return -1;
    }

    /** 꺼낸 결과: 꾸러미와 꺼낸 스택(비었으면 EMPTY). */
    public record Removed(ItemStack bundle, ItemStack stack) {}

    /** removeOne: 맨 앞 스택을 꺼낸다. 다 비면 "Items" 를 지운다. */
    public static Removed removeOne(ItemStack bundle) {
        NbtList items = bundle.tag().getList("Items", NbtIo.TAG_COMPOUND);
        if (items.size() == 0) return new Removed(bundle.tag().present() ? bundle : bundle.edit(t -> { }), ItemStack.EMPTY);   // getOrCreateTag
        ItemStack first = ItemStackNbt.read(items.getCompound(0));
        if (items.size() == 1) return new Removed(bundle.withoutTagKey("Items"), first);
        return new Removed(bundle.edit(t -> t.getList("Items", NbtIo.TAG_COMPOUND).remove(0)), first);
    }
}

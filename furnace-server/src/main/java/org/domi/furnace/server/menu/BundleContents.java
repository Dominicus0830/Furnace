// 바닐라 BundleContents(+Mutable): 가방(bundle) 안 아이템 목록과 무게(1 = 64칸). 가장 최근 것이 앞(0번)이다.
// 고른 칸(selectedItem)은 바닐라처럼 메모리에만 있다 — 저장·전송하지 않고 같은 값 비교에도 들지 않는다.
// 무게는 정확한 분수로 센다 — 아이템마다 1/최대 개수, 가방은 1/16 + 안의 무게, 벌이 든 아이템은 1.
package org.domi.furnace.server.menu;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ComponentPatch;
import org.domi.furnace.server.item.ItemStackCodecs;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.world.item.component.BundleContents", "net.minecraft.world.item.BundleItem"})
public final class BundleContents {

    public static final String KEY = "minecraft:bundle_contents";

    /** 고르지 않음(NO_SELECTED_ITEM_INDEX). */
    public static final int NONE = -1;

    private final List<ItemStack> items = new ArrayList<>();
    private int selected = NONE;
    private long num, den = 1;   // 무게 num/den (0..1)

    private BundleContents() { }

    /** 고른 칸을 함께 드는 컴포넌트 값. 목록으로서는 고른 칸이 없는 것과 같다. */
    private static final class Selected extends AbstractList<Object> {
        final List<Object> items;
        final int index;

        Selected(List<Object> items, int index) {
            this.items = items;
            this.index = index;
        }

        @Override public Object get(int i) { return items.get(i); }

        @Override public int size() { return items.size(); }
    }

    /** BundleItem 인가(색 없는 것과 16색). */
    public static boolean isBundle(ItemStack s) {
        if (s.isEmpty()) return false;
        String n = ItemTools.itemName(s);
        return n.equals("minecraft:bundle") || n.startsWith("minecraft:") && n.endsWith("_bundle");
    }

    /** BundleItem.toggleSelectedItem: 그 칸을 고른 스택(이미 고른 칸이거나 없는 칸이면 고르지 않음으로). 바뀌지 않으면 같은 스택. */
    public static ItemStack toggleSelected(ItemStack bundle, int index) {
        BundleContents c = of(bundle);
        if (c == null) return bundle;
        int before = c.selected;
        c.toggleSelected(index);
        return c.selected == before ? bundle : c.applyTo(bundle);
    }

    /** 그 가방 스택의 내용(컴포넌트가 없으면 null — 가방이 아니다). */
    public static BundleContents of(ItemStack bundle) {
        return ItemTools.component(bundle, KEY) instanceof List<?> raw ? read(raw) : null;
    }

    @SuppressWarnings("unchecked")
    private static BundleContents read(List<?> raw) {
        BundleContents c = new BundleContents();
        if (raw instanceof Selected sel) c.selected = sel.index;
        for (Object o : raw) {
            if (!(o instanceof Map<?, ?> m)) continue;
            ItemStack s = ItemStackCodecs.fromCanonical((Map<String, Object>) m);
            c.items.add(s);
            c.addWeight(weight(s), s.count());
        }
        return c;
    }

    /** 가방 스택에 이 내용을 담은 새 스택(비어도 빈 목록을 남긴다 — 컴포넌트 기본값이 빈 내용이다). */
    public ItemStack applyTo(ItemStack bundle) {
        List<Object> raw = new ArrayList<>(items.size());
        for (ItemStack s : items) raw.add(ItemStackCodecs.toCanonical(s));
        ItemStack out = ItemTools.with(bundle, KEY, raw);
        if (selected == NONE || !(out.patch().entries().get(KEY) instanceof List<?> stored)) return out;
        Map<String, Object> entries = new LinkedHashMap<>(out.patch().entries());
        entries.put(KEY, new Selected(List.copyOf(stored), selected));
        return new ItemStack(out.itemId(), out.count(), ComponentPatch.ofNormalized(entries));
    }

    public List<ItemStack> items() { return List.copyOf(items); }

    public boolean isEmpty() { return items.isEmpty(); }

    /** 고른 칸(없으면 {@link #NONE}). */
    public int selected() { return selected; }

    public void toggleSelected(int index) { selected = selected != index && index >= 0 && index < items.size() ? index : NONE; }

    /** 무게 분자/분모. */
    public long[] weight() { return new long[] {num, den}; }

    // ------------------------------------------------------------------ 분수

    private static long gcd(long a, long b) { return b == 0 ? Math.abs(a) : gcd(b, a % b); }

    private void set(long n, long d) {
        long g = gcd(n, d);
        if (g > 1) {
            n /= g;
            d /= g;
        }
        if (n != (int) n || d != (int) d) throw new ArithmeticException("overflow: bundle weight");   // Fraction 은 약분한 값이 int 를 넘으면 예외
        num = n;
        den = d;
    }

    /** 무게 += w × count (w = {분자, 분모}). */
    private void addWeight(long[] w, int count) {
        long g = gcd(count, w[1]);
        long n = w[0] * (count / g), d = w[1] / g;
        if (n != (int) n) throw new ArithmeticException("overflow: bundle weight");
        set(num * d + n * den, den * d);
    }

    /** checkAndCreate: 정규 값 목록의 무게를 셀 수 있는가(분수가 int 를 넘으면 컴포넌트로 받지 않는다). */
    public static boolean weightFits(Object items) {
        try {
            read((List<?>) items);
            return true;
        } catch (ArithmeticException tooHeavy) {
            return false;
        }
    }

    /** getWeight(stack): 가방이면 1/16 + 안의 무게, 벌이 들었으면 1, 아니면 1/최대 개수. */
    static long[] weight(ItemStack s) {
        BundleContents inner = of(s);
        if (inner != null) {
            long[] w = inner.weight();
            BundleContents sum = new BundleContents();
            sum.set(w[0] * 16 + w[1], w[1] * 16);   // 1/16 + w
            return sum.weight();
        }
        if (ItemTools.component(s, "minecraft:bees") instanceof List<?> bees && !bees.isEmpty()) return new long[] {1, 1};
        return new long[] {1, Math.max(1, Stacks.maxStack(s))};
    }

    /** Item.canFitInsideContainerItems — 셜커 상자만 못 들어간다. */
    public static boolean canFitInside(ItemStack s) { return !ItemTools.itemName(s).endsWith("shulker_box"); }

    /** getMaxAmountToAdd: 남은 무게 ÷ 한 개 무게의 몫(0 아래로는 안 간다). */
    public int maxAmountToAdd(ItemStack s) {
        long[] w = weight(s);
        long remainN = den - num;   // (1 - num/den) = (den - num)/den
        long n = remainN * w[1], d = den * w[0];   // (remainN/den) ÷ (w0/w1)
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, n / d));
    }

    private int findStackable(ItemStack s) {
        if (!Stacks.isStackable(s)) return -1;
        for (int i = 0; i < items.size(); i++) if (Stacks.isSameItemSameComponents(items.get(i), s)) return i;
        return -1;
    }

    /** tryInsert: 담을 수 있는 만큼(무게·최대) 앞에 넣고 담은 개수를 돌려준다. 담을 수 없으면 0. */
    public int tryInsert(ItemStack s) {
        if (s.isEmpty() || !canFitInside(s)) return 0;
        int i = Math.min(s.count(), maxAmountToAdd(s));
        if (i == 0) return 0;
        addWeight(weight(s), i);
        int idx = findStackable(s);
        if (idx != -1) {
            ItemStack old = items.remove(idx);
            items.add(0, old.withCount(old.count() + i));
        } else {
            items.add(0, s.withCount(i));
        }
        return i;
    }

    /** tryTransfer(slot, player): 칸의 스택에서 담을 수 있는 만큼 안전하게 꺼내(onTake 포함) 담는다. 담은 개수. */
    public int tryTransfer(Slot slot, MenuPlayer player) {
        ItemStack s = slot.getItem();
        if (s.isEmpty() || !canFitInside(s)) return 0;
        int max = maxAmountToAdd(s);
        return tryInsert(slot.safeTake(s.count(), max, player));
    }

    /** removeOne: 고른 칸(없으면 맨 앞) 스택을 통째로 꺼내고 고른 것을 푼다(비었으면 null). */
    public ItemStack removeOne() {
        if (items.isEmpty()) return null;
        ItemStack s = items.remove(selected != NONE && selected < items.size() ? selected : 0);
        long[] w = weight(s);
        set(num * w[1] - w[0] * s.count() * den, den * w[1]);
        selected = NONE;
        return s;
    }
}

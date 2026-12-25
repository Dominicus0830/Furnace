package org.domi.furnace.compat.nms;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.bukkit.entity.HumanEntity;

/**
 * 필드 리다이렉트 대상(entity.spec, 2026-12-22): 상자·깔때기 수레와 상자 배의 {@code itemStacks}·{@code lootTable}·{@code transaction}. 블록 쪽 {@link NmsBlockItems}·
 * {@link NmsBlockLoot} 와 같은 규칙이다 — 필드는 값만 다룬다(칸을 읽어도 전리품 표를 풀지 않고, 표를 지워도 칸을 채우지 않는다. 푸는 것은 Paper 메서드 몸통).
 * 읽은 스택은 칸에 묶여 있어 고치면 서버 칸이 바뀌고(그새 칸이 다른 값이 됐으면 떨어진다), 넣은 스택도 바닐라처럼 그 객체가 묶인다.
 * 월드 밖 엔티티는 기록했다가 넣을 때 재생한다.
 */
public final class NmsEntityItems {

    private NmsEntityItems() {}

    private static final String ITEMS = "ContainerEntity#items", ITEM = "ContainerEntity#item/", VIEWERS = "ContainerEntity#viewers";

    @SuppressWarnings("unchecked")
    private static List<org.domi.furnace.api.item.ItemStack> values(Entity self) {
        return (List<org.domi.furnace.api.item.ItemStack>) self.furnaceNamedField("ContainerEntity#itemStacks", ITEMS);
    }

    private static void put(Entity self, int slot, org.domi.furnace.api.item.ItemStack v) { self.furnaceSetNamedField("ContainerEntity#itemStacks", ITEM + slot, v); }

    /** 스택을 고친 결과를 칸에 쓴다: 칸이 아직 그 값일 때만(엔티티의 주인 스레드라 읽기와 쓰기 사이에 끼어들 것이 없다). */
    private static ItemStack bind(Entity self, int slot, ItemStack s) {
        s.furnaceBindLive((expect, next) -> swap(self, slot, expect, next));
        return s;
    }

    private static boolean swap(Entity self, int slot, org.domi.furnace.api.item.ItemStack expect, org.domi.furnace.api.item.ItemStack next) {
        NmsEntityOwner.write(self, "ContainerEntity#itemStacks");
        if (!values(self).get(slot).equals(expect)) return false;
        put(self, slot, next);
        return true;
    }

    /** 칸 목록 — 엔티티마다 늘 같은 보기. */
    public static NonNullList<ItemStack> items(Entity self) { return self.furnacePaperValue(ITEMS, () -> new View(new Slots(self))); }

    /**
     * {@code this.itemStacks = list}(Paper clearItemStacks·생성자·읽기): 넣은 목록의 스택들을 서버 칸에 옮겨 담고 스택마다 그 칸에 묶는다. 필드가 주는 목록은
     * 여전히 위의 보기다. 서버 칸 수는 고정이라 더 긴 목록은 남는 칸이 모두 비어 있을 때만 받는다.
     */
    public static void items(Entity self, NonNullList<ItemStack> list) {
        if (list == self.furnacePaperValue(ITEMS)) return;
        int size = values(self).size();
        for (int i = size; i < list.size(); i++) if (!list.get(i).isEmpty()) throw misfit(list, size);
        if (list.size() < size) throw misfit(list, size);
        for (int i = 0; i < size; i++) {
            ItemStack s = list.get(i);
            put(self, i, s.furnaceValue());
            if (!s.isEmpty()) bind(self, i, s);   // 빈 스택은 바닐라가 나눠 쓰는 상수일 수 있다
        }
    }

    private static UnsupportedNmsCall misfit(List<ItemStack> list, int size) {
        return new UnsupportedNmsCall("ContainerEntity#itemStacks", "a list of " + list.size() + " stacks does not fit the " + size + " slots of this container");
    }

    private static final class Slots extends AbstractList<ItemStack> {
        private final Entity self;

        Slots(Entity self) { this.self = self; }

        @Override
        public ItemStack get(int i) { return ItemStack.liveContainerSlot((expect, next) -> swap(self, i, expect, next), values(self).get(i)); }

        @Override
        public ItemStack set(int i, ItemStack v) {
            ItemStack old = get(i);
            put(self, i, v.furnaceValue());
            if (!v.isEmpty()) bind(self, i, v);
            return old;
        }

        @Override
        public int size() { return values(self).size(); }
    }

    private static final class View extends NonNullList<ItemStack> {
        View(List<ItemStack> body) { super(body, ItemStack.EMPTY); }
    }

    private static String lootKey(Entity self) {
        return (self instanceof net.minecraft.world.entity.vehicle.AbstractChestBoat ? "ChestBoat" : "AbstractMinecartContainer") + "#lootTable";
    }

    /** 아직 안 푼 전리품 표(없으면 null). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static ResourceKey lootTable(Entity self) {
        String id = (String) self.furnaceNamedField("ContainerEntity#lootTable", lootKey(self));
        return id == null ? null : NmsBlockFields.lootTable(id);
    }

    @SuppressWarnings("rawtypes")
    public static void lootTable(Entity self, ResourceKey v) {
        self.furnaceSetNamedField("ContainerEntity#lootTable", lootKey(self), v == null ? null : v.location().toString());
    }

    /**
     * {@code transaction}(getViewers): 플러그인이 onOpen 으로 직접 넣은 사람 + 지금 서버에서 그 용기의 창을 연 플레이어. 서버 창은 서버가 여닫으므로 여기서
     * 넣고 빼는 것은 앞의 목록만 바꾼다.
     */
    public static List<HumanEntity> viewers(Entity self) { return self.furnacePaperValue(VIEWERS, () -> new Viewers(self)); }

    public static void viewers(Entity self, List<HumanEntity> list) { ((Viewers) viewers(self)).own = list; }

    private static final class Viewers extends AbstractList<HumanEntity> {
        private final Entity self;
        private volatile List<HumanEntity> own = new ArrayList<>();

        Viewers(Entity self) { this.self = self; }

        private List<HumanEntity> now() {
            List<HumanEntity> out = new ArrayList<>(own);
            if (self.furnaceNotInWorld()) return out;
            for (Object id : (List<?>) self.furnaceNamedField("ContainerEntity#transaction", VIEWERS)) {
                HumanEntity p = org.bukkit.Bukkit.getPlayer((UUID) id);
                if (p != null && !out.contains(p)) out.add(p);
            }
            return out;
        }

        @Override public HumanEntity get(int i) { return now().get(i); }

        @Override public int size() { return now().size(); }

        @Override public Iterator<HumanEntity> iterator() { return java.util.Collections.unmodifiableList(now()).iterator(); }

        @Override public boolean add(HumanEntity who) { return own.add(who); }

        @Override public boolean remove(Object who) { return own.remove(who); }
    }
}

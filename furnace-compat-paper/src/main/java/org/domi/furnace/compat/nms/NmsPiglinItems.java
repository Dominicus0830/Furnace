package org.domi.furnace.compat.nms;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import org.domi.furnace.api.entity.MobState;

/**
 * Paper {@code Piglin.allowedBarterItems}·{@code interestItems}(Set&lt;Item&gt;)의 값: 서버 피글린의 같은 이름 집합(아이템 키)을 읽고 쓰는 보기.
 * 부를 때마다 서버를 읽는다(월드의 피글린은 주인 스레드로 넘긴다 — {@code Entity#furnaceEquipmentCall}). 월드 밖 피글린은 서버 집합이 없어 UnsupportedNmsCall.
 */
final class NmsPiglinItems extends AbstractSet<Item> {

    private final Piglin owner;
    private final boolean barter;

    NmsPiglinItems(Piglin owner, boolean barter) {
        this.owner = owner;
        this.barter = barter;
    }

    private String what() { return barter ? "Piglin#allowedBarterItems" : "Piglin#interestItems"; }

    private <T> T call(java.util.function.Function<MobState, T> task) {
        return owner.furnaceEquipmentCall(what(), l -> {
            if (!(l instanceof MobState m)) throw new UnsupportedNmsCall(what(), "the entity is not a mob");
            return task.apply(m);
        });
    }

    private Set<String> keys() { return call(m -> new LinkedHashSet<>(barter ? m.piglinBarterItems() : m.piglinInterestItems())); }

    static void replace(Piglin self, boolean barter, Set<Item> value) {
        java.util.Objects.requireNonNull(value, "value");
        NmsPiglinItems view = new NmsPiglinItems(self, barter);
        Set<String> want = new LinkedHashSet<>();
        for (Item i : value) want.add(i.furnaceKey());
        for (String k : view.keys()) if (!want.contains(k)) view.removeKey(k);
        for (String k : want) view.addKey(k);
    }

    private boolean addKey(String key) { return call(m -> barter ? m.piglinAddBarterItem(key) : m.piglinAddInterestItem(key)); }

    private boolean removeKey(String key) { return call(m -> barter ? m.piglinRemoveBarterItem(key) : m.piglinRemoveInterestItem(key)); }

    @Override public int size() { return keys().size(); }

    @Override public boolean contains(Object o) { return o instanceof Item i && keys().contains(i.furnaceKey()); }

    @Override public boolean add(Item item) { return addKey(item.furnaceKey()); }

    @Override public boolean remove(Object o) { return o instanceof Item i && removeKey(i.furnaceKey()); }

    @Override
    public Iterator<Item> iterator() {
        ArrayList<Item> now = new ArrayList<>();
        for (String k : keys()) now.add(Item.byKey(k));
        Iterator<Item> it = now.iterator();
        return new Iterator<>() {
            private Item last;

            @Override public boolean hasNext() { return it.hasNext(); }

            @Override public Item next() { return last = it.next(); }

            @Override public void remove() {
                if (last == null) throw new IllegalStateException();
                removeKey(last.furnaceKey());
                last = null;
            }
        };
    }
}

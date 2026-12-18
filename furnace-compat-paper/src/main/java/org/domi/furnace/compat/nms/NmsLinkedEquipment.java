package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/**
 * 몹의 {@code handItems}(주 손·보조 손)·{@code armorItems}(발·다리·가슴·머리) 목록(2026-12-18): 월드에 있는 몹이면 서버 몹의 장비 칸이 사실이다.
 * 읽으면 칸에 묶인 스택({@link ItemStack#liveContainerSlot})을 주고, 쓰면 소리·이벤트 없이 그 칸을 바꾼다(바닐라는 목록 칸만 바꾼다). 월드 밖 몹은 Paper 처럼 제 목록이다.
 */
public final class NmsLinkedEquipment extends NonNullList<ItemStack> {

    private static final String[] HANDS = {"mainhand", "offhand"};
    private static final String[] ARMOR = {"feet", "legs", "chest", "head"};

    private final Mob owner;
    private final String[] slots;

    public NmsLinkedEquipment(Mob owner, boolean hands) {
        super(new ArrayList<>(Collections.nCopies(hands ? HANDS.length : ARMOR.length, ItemStack.EMPTY)), ItemStack.EMPTY);
        this.owner = owner;
        this.slots = hands ? HANDS : ARMOR;
    }

    private boolean linked() { return owner.furnaceHandleOrNull() != null; }

    private ItemStack live(String slot, org.domi.furnace.api.item.ItemStack now) {
        return ItemStack.liveContainerSlot((expect, next) -> owner.furnaceEquipmentCall("Mob#equipment", s -> {
            if (!s.equipment(slot).equals(expect)) return false;
            s.setEquipment(slot, next, true);
            return true;
        }), now);
    }

    @Override
    public ItemStack get(int index) {
        if (!linked()) return super.get(index);
        String slot = slots[index];
        return live(slot, owner.furnaceEquipmentCall("Mob#getItemBySlot", s -> s.equipment(slot)));
    }

    @Override
    public ItemStack set(int index, ItemStack value) {
        if (!linked()) return super.set(index, value);
        String slot = slots[index];
        var next = java.util.Objects.requireNonNull(value, "value").furnaceValue();
        var old = owner.furnaceEquipmentCall("Mob#setItemSlot", s -> {
            var before = s.equipment(slot);
            s.setEquipment(slot, next, true);
            return before;
        });
        return live(slot, old);
    }
}

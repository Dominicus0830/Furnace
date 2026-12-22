package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.entity.LivingEntityState;

/**
 * 몹·갑옷 거치대의 {@code handItems}(주 손·보조 손)·{@code armorItems}(발·다리·가슴·머리)와 몹의 {@code bodyArmorItem} 칸(2026-12-18): 월드에 있으면 서버 엔티티의 장비
 * 칸이 사실이다. 읽으면 칸에 묶인 스택({@link ItemStack#liveContainerSlot})을 주고, 쓰면 소리·이벤트 없이 그 칸을 바꾼다(바닐라는 목록 칸만 바꾼다).
 *
 * <p>월드 밖(12-22): 쓰기는 월드 밖 상태(DetachedEntityHandle)에 기록돼 넣을 때 서버 엔티티로 간다. 놓은 스택 객체는 이 목록이 쥐어 바닐라처럼 같은 객체를 돌려주고,
 * 그 뒤 고친 내용은 {@link #flush} 가 넣기 직전에 기록한다. 넣은 뒤에도 그 객체를 쥐고 고치는 것은 서버 칸에 닿지 않는다(다시 읽으면 칸에 묶인 스택을 준다).
 */
public final class NmsLinkedEquipment extends NonNullList<ItemStack> {

    public static final String[] HANDS = {"mainhand", "offhand"}, ARMOR = {"feet", "legs", "chest", "head"}, BODY = {"body"};

    private final LivingEntity owner;
    private final String[] slots;
    /** 월드 밖에서 쥔 객체와, 그 객체를 기록할 때의 값. */
    private final ItemStack[] held;
    private final org.domi.furnace.api.item.ItemStack[] recorded;

    public NmsLinkedEquipment(LivingEntity owner, String[] slots) {
        super(new ArrayList<>(Collections.nCopies(slots.length, ItemStack.EMPTY)), ItemStack.EMPTY);
        this.owner = owner;
        this.slots = slots;
        this.held = new ItemStack[slots.length];
        this.recorded = new org.domi.furnace.api.item.ItemStack[slots.length];
    }

    /** 월드 밖 상태 손잡이, 월드에 있으면 null. */
    private LivingEntityState outside() {
        if (owner.furnaceHandleOrNull() != null) return null;
        return owner.getBukkitEntity().furnaceHandle() instanceof DetachedEntityHandle d && d.stateNow().orElse(null) instanceof LivingEntityState st ? st : null;
    }

    private ItemStack live(String slot, org.domi.furnace.api.item.ItemStack now) {
        return ItemStack.liveContainerSlot((expect, next) -> owner.furnaceEquipmentCall("LivingEntity#equipment", s -> {
            if (!s.equipment(slot).equals(expect)) return false;
            s.setEquipment(slot, next, true);
            return true;
        }), now);
    }

    @Override
    public ItemStack get(int index) {
        String slot = slots[index];
        var out = outside();
        if (out != null) {
            synchronized (this) {
                var now = out.equipment(slot);
                if (held[index] == null || !now.equals(recorded[index])) {   // 처음 읽거나 Bukkit 쪽에서 그 사이 바꿨다
                    held[index] = now.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(now, now.amount());
                    recorded[index] = now;
                }
                return held[index];
            }
        }
        return live(slot, owner.furnaceEquipmentCall("LivingEntity#getItemBySlot", s -> s.equipment(slot)));
    }

    @Override
    public ItemStack set(int index, ItemStack value) {
        String slot = slots[index];
        var next = java.util.Objects.requireNonNull(value, "value").furnaceValue();
        var out = outside();
        if (out != null) {
            synchronized (this) {
                var old = get(index);
                out.setEquipment(slot, next, true);
                held[index] = value;
                recorded[index] = out.equipment(slot);
                return old;
            }
        }
        var old = owner.furnaceEquipmentCall("LivingEntity#setItemSlot", s -> {
            var before = s.equipment(slot);
            s.setEquipment(slot, next, true);
            return before;
        });
        return live(slot, old);
    }

    /** 월드에 넣기 직전: 쥔 객체를 놓은 뒤 고친 것(개수·이름 등)을 월드 밖 상태에 기록한다. */
    public synchronized void flush() {
        var out = outside();
        if (out == null) return;
        for (int i = 0; i < slots.length; i++) {
            if (held[i] == null || held[i] == ItemStack.EMPTY) continue;
            var now = held[i].furnaceValue();
            if (now.equals(recorded[i]) || !out.equipment(slots[i]).equals(recorded[i])) continue;
            out.setEquipment(slots[i], now, true);
            recorded[i] = out.equipment(slots[i]);
        }
    }
}

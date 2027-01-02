package net.minecraft.world.entity;

import java.util.EnumMap;
import java.util.Objects;
import net.minecraft.world.item.ItemStack;

/**
 * 장비 칸 표(1.21.5+, Mojang 이름 shim). 플러그인이 만든 것은 바닐라처럼 값 표이고, 생물에 매인 것은
 * {@link org.domi.furnace.compat.nms.NmsLinkedEquipment} 가 덮는다.
 */
public class EntityEquipment {

    private final EnumMap<EquipmentSlot, ItemStack> items = new EnumMap<>(EquipmentSlot.class);

    public EntityEquipment() {}

    public ItemStack set(EquipmentSlot slot, ItemStack stack) {
        return Objects.requireNonNullElse(items.put(slot, stack), ItemStack.EMPTY);
    }

    public ItemStack get(EquipmentSlot slot) { return items.getOrDefault(slot, ItemStack.EMPTY); }

    public boolean has(EquipmentSlot slot) { return !get(slot).isEmpty(); }

    public boolean isEmpty() {
        for (ItemStack stack : items.values()) if (!stack.isEmpty()) return false;
        return true;
    }

    /** 바닐라: 든 물건마다 inventoryTick. 아이템 틱은 서버가 하는 일이라 플러그인 표에서는 없다. */
    public void tick(Entity entity) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("EntityEquipment#tick", "the server already ticks equipped items itself");
    }

    public void setAll(EntityEquipment other) {
        items.clear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = other.get(slot);
            if (!stack.isEmpty()) items.put(slot, stack);
        }
    }

    public void dropAll(LivingEntity entity) {
        for (ItemStack stack : items.values()) org.domi.furnace.compat.nms.NmsLinkedEquipment.drop(entity, stack);
        clear();
    }

    public void clear() { items.replaceAll((slot, stack) -> ItemStack.EMPTY); }
}

// 바닐라 Equippable 컴포넌트를 읽은 값: 어느 칸에 입고, 어떤 소리가 나고, 누가 입을 수 있나.
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;

/** allowedEntities 는 저장 모양 그대로("#태그"·이름 하나·이름 목록), null 이면 누구나. */
@VanillaPort("net.minecraft.world.item.equipment.Equippable")
public record Equippable(EquipmentSlot slot, String equipSound, Object allowedEntities, boolean dispensable, boolean swappable, boolean damageOnHurt) {

    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    /** 스택의 minecraft:equippable. 없으면 null. */
    public static Equippable of(ItemStack stack) {
        if (!(ItemTools.component(stack, "minecraft:equippable") instanceof Map<?, ?> m)) return null;
        Object sound = m.get("equip_sound");
        if (sound instanceof Map<?, ?> direct) sound = direct.get("sound_id");   // 등록 안 된 소리를 바로 적은 것
        return new Equippable(slotByName(m.get("slot")), sound == null ? "minecraft:item.armor.equip_generic" : sound.toString(),
                m.get("allowed_entities"), flag(m, "dispensable"), flag(m, "swappable"), flag(m, "damage_on_hurt"));
    }

    /** 스택을 입는 칸만. 장착 아이템이 아니면 null. */
    public static EquipmentSlot slotOf(ItemStack stack) {
        return ItemTools.component(stack, "minecraft:equippable") instanceof Map<?, ?> m ? slotByName(m.get("slot")) : null;
    }

    /** 엔티티 종류 이름("minecraft:horse")으로 묻는다 — 플레이어는 EntityType 이 없어서. */
    public boolean canBeEquippedBy(String type) {
        if (allowedEntities == null) return true;
        if (allowedEntities instanceof List<?> l) return l.contains(type);
        String s = allowedEntities.toString();
        if (!s.startsWith("#")) return s.equals(type);
        int[] ids = ItemContext.gameplayTags().ids("minecraft:entity_type", s.substring(1));
        if (ids == null) return false;
        int id = ItemContext.id("minecraft:entity_type", type);
        for (int i : ids) if (i == id) return true;
        return false;
    }

    private static EquipmentSlot slotByName(Object name) {
        for (EquipmentSlot s : SLOTS) if (s.slotName().equals(name)) return s;
        throw new IllegalArgumentException("Unknown equipment slot: " + name);
    }

    private static boolean flag(Map<?, ?> m, String key) {
        Object v = m.get(key);
        return v == null || (v instanceof Boolean b ? b : ((Number) v).intValue() != 0);
    }
}

// 바닐라 Equippable 컴포넌트를 읽은 값: 어느 칸에 입고, 어떤 소리가 나고, 누가 입을 수 있나.
package org.domi.furnace.server.item;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;

/** allowedEntities 는 저장 모양 그대로("#태그"·이름 하나·이름 목록), null 이면 누구나. */
@VanillaPort("net.minecraft.world.item.equipment.Equippable")
public record Equippable(EquipmentSlot slot, String equipSound, Object allowedEntities, boolean dispensable, boolean swappable, boolean damageOnHurt,
        boolean equipOnInteract, boolean canBeSheared, String shearingSound) {

    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    /** 스택의 minecraft:equippable. 없으면 null. */
    public static Equippable of(ItemStack stack) {
        if (!(ItemTools.component(stack, "minecraft:equippable") instanceof Map<?, ?> m)) return null;
        return new Equippable(slotByName(m.get("slot")), sound(m, "equip_sound", "minecraft:item.armor.equip_generic"),
                m.get("allowed_entities"), flag(m, "dispensable", true), flag(m, "swappable", true), flag(m, "damage_on_hurt", true),
                flag(m, "equip_on_interact", false), flag(m, "can_be_sheared", false), sound(m, "shearing_sound", "minecraft:item.shears.snip"));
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

    /** 소리 이름. 등록 안 된 소리를 바로 적은 것({sound_id, range})이면 그 이름. */
    private static String sound(Map<?, ?> m, String key, String fallback) {
        Object v = m.get(key);
        if (v instanceof Map<?, ?> direct) v = direct.get("sound_id");
        return v == null ? fallback : v.toString();
    }

    private static boolean flag(Map<?, ?> m, String key, boolean fallback) {
        Object v = m.get(key);
        return v == null ? fallback : v instanceof Boolean b ? b : ((Number) v).intValue() != 0;
    }
}

package org.domi.furnace.compat.paper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.domi.furnace.api.item.AttributeModifiers;

/** Bukkit 속성·수정자 ↔ Furnace API 바꾸기(Paper CraftAttribute·CraftAttributeInstance.convert·AttributeMappings 와 같은 규칙). */
public final class BukkitAttributes {
    private BukkitAttributes() {}

    /** Bukkit 속성 → API 속성(같은 키). */
    public static org.domi.furnace.api.entity.attribute.Attribute api(org.bukkit.attribute.Attribute a) {
        return org.domi.furnace.api.entity.attribute.Attribute.of(a.getKey().toString());
    }

    /** API 속성 → Bukkit 속성(모르는 키면 null). */
    public static org.bukkit.attribute.Attribute bukkit(org.domi.furnace.api.entity.attribute.Attribute a) {
        return org.bukkit.attribute.Attribute.byKey(NamespacedKey.fromString(a.key()));
    }

    /** Paper convert(nms): 칸 묶음 없는 엔티티 수정자는 ANY. */
    public static org.bukkit.attribute.AttributeModifier bukkit(org.domi.furnace.api.entity.attribute.AttributeModifier m) {
        return new org.bukkit.attribute.AttributeModifier(NamespacedKey.fromString(m.id()), m.amount(),
                org.bukkit.attribute.AttributeModifier.Operation.values()[m.operation().ordinal()], EquipmentSlotGroup.ANY);
    }

    public static org.domi.furnace.api.entity.attribute.AttributeModifier api(org.bukkit.attribute.AttributeModifier m) {
        return new org.domi.furnace.api.entity.attribute.AttributeModifier(m.getKey().toString(), m.getAmount(),
                AttributeModifiers.Operation.values()[m.getOperation().ordinal()]);
    }

    public static List<org.bukkit.attribute.AttributeModifier> bukkit(List<org.domi.furnace.api.entity.attribute.AttributeModifier> ms) {
        List<org.bukkit.attribute.AttributeModifier> out = new java.util.ArrayList<>(ms.size());
        for (var m : ms) out.add(bukkit(m));
        return out;
    }

    /** Paper AttributeMappings.uuidToKey: 옛 바닐라 수정자 UUID 는 1.21 이름, 나머지는 minecraft:&lt;UUID&gt;. */
    public static NamespacedKey uuidToKey(UUID uuid) {
        NamespacedKey k = BY_UUID.get(uuid);
        return k != null ? k : NamespacedKey.minecraft(uuid.toString());
    }

    // Paper AttributeMappings 표 그대로(같은 순서 — 겹치는 UUID 는 뒤의 것이 이긴다, 철자도 Paper 그대로)
    private static final Map<UUID, NamespacedKey> BY_UUID = new HashMap<>();

    private static void put(String uuid, String key) { BY_UUID.put(UUID.fromString(uuid), NamespacedKey.minecraft(key)); }

    static {
        put("c1c72771-8b8e-ba4a-ace0-81a93c8928b2", "armor.body");
        put("7107de5e-7ce8-4030-940e-514c1f160890", "effect.slowness");
        put("60b1b7db-fffd-4ad0-817c-d6c6a93d8a45", "enchantment.aqua_affinity");
        put("49455a49-7ec5-45ba-b886-3b90b23a1718", "attacking");
        put("020e0dfb-87ae-4653-9556-831010e291a0", "attacking");
        put("55fced67-e92a-486e-9800-b47f202c4386", "effect.minining_fatigue");
        put("b9716dbd-50df-4080-850e-70347d24e687", "enchantment.soul_speed");
        put("92437d00-c3a7-4f2e-8f6c-1f21585d5dd0", "enchantment.swift_sneak");
        put("5cd17e52-a79a-43d3-a529-90fde04b181e", "drinking");
        put("736565d2-e1a7-403d-a3f8-1aeb3e302542", "creative_mode_block_range");
        put("3ceb37c0-db62-46b5-bd02-785457b01d96", "enchantment.efficiency");
        put("5d6f0ba2-1186-46ac-b896-c61c5cee99cc", "effect.health_boost");
        put("7e0292f2-9434-48d5-a29f-9583af7df27f", "covered");
        put("eae29cf0-701e-4ed6-883a-96f798f3dab5", "effect.absorption");
        put("98491ef6-97b1-4584-ae82-71a8cc85cf73", "creative_mode_entity_range");
        put("cc5af142-2bd2-4215-b636-2605aed11727", "effect.unluck");
        put("d8499b04-0e66-4726-ab29-64469d734e0d", "armor.leggings");
        put("5d3d087b-debe-4037-b53e-d84f3ff51f17", "enchantment.sweeping_edge");
        put("91aeaa56-376b-4498-935b-2f7f68070635", "effect.speed");
        put("87f46a96-686f-4796-b035-22e16ee9e038", "enchantment.soul_speed");
        put("07a65791-f64d-4e79-86c7-f83932f007ec", "enchantment.respiration");
        put("9e362924-01de-4ddd-a2b2-d0f7a405a174", "suffocating");
        put("662a6b8d-da3e-4c1c-8813-96ea6097278d", "sprinting");
        put("9f3d476d-c118-4544-8365-64846904b48e", "armor.chestplate");
        put("b572ecd2-ac0c-4071-abde-9594af072a37", "enchantment.fire_protection");
        put("648d7064-6a60-4f59-8abe-c2c23a6dd7a9", "effect.strength");
        put("fa233e1c-4180-4865-b01b-bcce9785aca3", "base_attack_speed");
        put("c0105bf3-aef8-46b0-9ebc-92943757ccbe", "effect.jump_boost");
        put("03c3c89d-7037-4b42-869f-b146bcb64d2e", "effect.luck");
        put("1eaf83ff-7207-4596-b37a-d7a07b3ec4ce", "powder_snow");
        put("845db27c-c624-495f-8c9f-6020a9a58b6b", "armor.boots");
        put("af8b6e3f-3328-4c0a-aa36-5ba2bb9dbef3", "effect.haste");
        put("2ad3f246-fee1-4e67-b886-69fd380bb150", "armor.helmet");
        put("b9766b59-9566-4402-bc1f-2ee2a276d836", "baby");
        put("22653b89-116e-49dc-9b6b-9971489b5be5", "effect.weakness");
        put("40a9968f-5c66-4e2f-b7f4-2ec2f4b3e450", "enchantment.blast_protection");
        put("6555be74-63b3-41f1-a245-77833b3c2562", "evil");
        put("766bfa64-11f3-11ea-8d71-362b9e155667", "baby");
        put("11dc269a-4476-46c0-aff3-9e17d7eb6801", "enchantment.depth_strider");
        put("cb3f55d3-645c-4f38-a497-9c13a33db5cf", "base_attack_damage");
    }
}

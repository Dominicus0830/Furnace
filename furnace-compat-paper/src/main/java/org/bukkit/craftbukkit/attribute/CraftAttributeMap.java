package org.bukkit.craftbukkit.attribute;

import java.util.Locale;
import java.util.Map;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;

/** 속성 이름 바꾸기(CraftBukkit {@code CraftAttributeMap}). 1.16 이전 아이템·설정에 남은 옛 이름을 지금 이름으로 고친다. */
public class CraftAttributeMap implements org.bukkit.attribute.Attributable {

    private static final Map<String, String> LEGACY = Map.ofEntries(
            Map.entry("generic.maxHealth", "generic.max_health"),
            Map.entry("Max Health", "generic.max_health"),
            Map.entry("zombie.spawnReinforcements", "zombie.spawn_reinforcements"),
            Map.entry("Spawn Reinforcements Chance", "zombie.spawn_reinforcements"),
            Map.entry("horse.jumpStrength", "horse.jump_strength"),
            Map.entry("Jump Strength", "horse.jump_strength"),
            Map.entry("generic.followRange", "generic.follow_range"),
            Map.entry("Follow Range", "generic.follow_range"),
            Map.entry("generic.knockbackResistance", "generic.knockback_resistance"),
            Map.entry("Knockback Resistance", "generic.knockback_resistance"),
            Map.entry("generic.movementSpeed", "generic.movement_speed"),
            Map.entry("Movement Speed", "generic.movement_speed"),
            Map.entry("generic.flyingSpeed", "generic.flying_speed"),
            Map.entry("Flying Speed", "generic.flying_speed"),
            Map.entry("generic.attackDamage", "generic.attack_damage"),
            Map.entry("generic.attackKnockback", "generic.attack_knockback"),
            Map.entry("generic.attackSpeed", "generic.attack_speed"),
            Map.entry("generic.armorToughness", "generic.armor_toughness"));

    private final org.bukkit.attribute.Attributable owner;
    /** 플러그인이 건넨 NMS 속성 지도(Paper 생성자). 엔티티의 것이면 null. */
    private final net.minecraft.world.entity.ai.attributes.AttributeMap handle;

    /** 그 엔티티의 속성 지도. */
    public CraftAttributeMap(org.bukkit.attribute.Attributable owner) {
        this.owner = owner;
        this.handle = null;
    }

    /** Paper 생성자: NMS 속성 지도를 그대로 감싼다. */
    public CraftAttributeMap(net.minecraft.world.entity.ai.attributes.AttributeMap handle) {
        this.owner = null;
        this.handle = handle;
    }

    @Override
    public org.bukkit.attribute.AttributeInstance getAttribute(Attribute attribute) {
        if (handle == null) return owner.getAttribute(attribute);
        com.google.common.base.Preconditions.checkArgument(attribute != null, "attribute");
        var nms = handle.getInstance(nms(attribute));
        return nms == null ? null : new CraftAttributeInstance(nms, attribute);
    }

    @Override
    public void registerAttribute(Attribute attribute) {
        if (handle == null) {
            owner.registerAttribute(attribute);
            return;
        }
        com.google.common.base.Preconditions.checkArgument(attribute != null, "attribute");
        handle.registerAttribute(nms(attribute));
    }

    private static net.minecraft.world.entity.ai.attributes.Attribute nms(Attribute attribute) {
        return net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.get(CraftNamespacedKey.toMinecraft(attribute.getKey()));
    }

    /** 지금 이름으로. 고친 뒤에도 대문자·공백이 있으면(키가 될 수 없으면) null. */
    public static String convertIfNeeded(String nms) {
        if (nms == null) return null;
        String name = LEGACY.getOrDefault(nms, nms);
        return name.toLowerCase(Locale.ROOT).equals(name) && name.indexOf(' ') == -1 ? name : null;
    }

    public static Attribute fromMinecraft(String nms) { return Registry.ATTRIBUTE.get(CraftNamespacedKey.fromString(nms)); }
}

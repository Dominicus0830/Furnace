// 이 파일은 tools/compat/gen-bukkit-registries.py 가 만든다 — 손으로 고치지 않는다.
// 마법 부여 레지스트리 1.21.1. 상수 이름은 키를 대문자로 한 것이다.
package org.bukkit.enchantments;

import java.util.HashMap;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;

/**
 * 마법 부여 종류. 키(minecraft:sharpness)로 구분한다. 최대 레벨·비용·붙는 아이템·함께 못 붙는 것은 서버 정의(데이터 팩이 바꿀 수 있음,
 * {@code gameRegistries().enchantment})에서 읽는다 — Paper CraftEnchantment 가 NMS 정의에서 읽는 것과 같은 값.
 */
public class Enchantment implements Keyed {

    private static final Map<String, Enchantment> BY_KEY = new LinkedHashMap<>();



    public static final Enchantment BINDING_CURSE = create("binding_curse");


    public static final Enchantment CHANNELING = create("channeling");

    public static final Enchantment DEPTH_STRIDER = create("depth_strider");


    public static final Enchantment FIRE_ASPECT = create("fire_aspect");



    public static final Enchantment FROST_WALKER = create("frost_walker");
    public static final Enchantment IMPALING = create("impaling");

    public static final Enchantment KNOCKBACK = create("knockback");

    public static final Enchantment LOYALTY = create("loyalty");

    public static final Enchantment LURE = create("lure");
    public static final Enchantment MENDING = create("mending");
    public static final Enchantment MULTISHOT = create("multishot");
    public static final Enchantment PIERCING = create("piercing");




    public static final Enchantment QUICK_CHARGE = create("quick_charge");

    public static final Enchantment RIPTIDE = create("riptide");

    public static final Enchantment SILK_TOUCH = create("silk_touch");

    public static final Enchantment SOUL_SPEED = create("soul_speed");
    public static final Enchantment SWEEPING_EDGE = create("sweeping_edge");
    public static final Enchantment SWIFT_SNEAK = create("swift_sneak");
    public static final Enchantment THORNS = create("thorns");

    public static final Enchantment VANISHING_CURSE = create("vanishing_curse");


    private final NamespacedKey key;

    protected Enchantment(NamespacedKey key) { this.key = key; }

    private static Enchantment create(String path) {
        Enchantment e = new org.bukkit.craftbukkit.enchantments.CraftEnchantment(NamespacedKey.minecraft(path), null);
        BY_KEY.put(path, e);
        return e;
    }

    @Override
    public NamespacedKey getKey() { return key; }

    /** 키로 찾는다(minecraft 네임스페이스만). 없으면 null. */
    public static Enchantment getByKey(NamespacedKey key) {
        if (key == null || !NamespacedKey.MINECRAFT.equals(key.getNamespace())) return null;
        return BY_KEY.get(key.getKey());
    }

    /**
     * @deprecated 키 문자열(소문자로 바꿔 읽는다)로 찾는다. null 이면 null. 옛 이름(DAMAGE_ALL)은 Paper 처럼 클래스를 올릴 때 바꾼 다리
     * (compat.nms.ApiRenames)가 먼저 새 이름으로 바꿔 넘긴다.
     */
    @Deprecated
    public static Enchantment getByName(String name) {
        if (name == null) return null;
        return getByKey(NamespacedKey.fromString(name.toLowerCase(Locale.ROOT)));
    }

    /** "minecraft:sharpness"·"sharpness"·"SHARPNESS" 로 찾는다. 없으면 null. */
    public static Enchantment fromKey(String name) {
        if (name == null) return null;
        String k = name.strip().toLowerCase(Locale.ROOT);
        if (k.startsWith("minecraft:")) k = k.substring("minecraft:".length());
        return BY_KEY.get(k);
    }

    /** 모든 마법 부여(키 순). */
    public static Iterable<Enchantment> all() { return Collections.unmodifiableCollection(BY_KEY.values()); }

    private org.domi.furnace.api.registry.EnchantmentDefinition definition() {
        return registries().enchantment(key.toString()).orElseThrow(() -> new IllegalStateException("the server has no definition for enchantment " + key));
    }

    private static org.domi.furnace.api.registry.GameRegistries registries() { return org.domi.furnace.compat.paper.Compat.furnace().gameRegistries(); }

    /** 묶음(태그 "#…" 하나 또는 id 목록)에 id 가 드는가 — 바닐라 HolderSet.contains. */
    private static boolean contains(String registry, java.util.List<String> set, String id) {
        if (set.size() == 1 && set.get(0).startsWith("#")) return registries().isTagged(registry, set.get(0).substring(1), id);
        return set.contains(id);
    }

    public int getMaxLevel() { return definition().maxLevel(); }

    /** 바닐라 Enchantment.getMinLevel 은 늘 1. */
    public int getStartLevel() { return 1; }

    /** Paper: handle.canEnchant(asNMSCopy(item)) = 붙는 아이템 묶음에 그 아이템 종류가 드는가(빈 스택은 공기). */
    public boolean canEnchantItem(org.bukkit.inventory.ItemStack item) {
        String id = item == null ? "minecraft:air" : item.getType().getKey().toString();
        return contains("minecraft:item", definition().supportedItems(), id);
    }

    /** Paper: !Enchantment.areCompatible — 같은 것이거나 어느 한쪽의 함께 못 붙는 묶음에 다른 쪽이 들면 충돌. */
    public boolean conflictsWith(Enchantment other) {
        if (other == null) return false;
        if (other.equals(this)) return true;
        String a = key.toString(), b = other.key.toString();
        return contains("minecraft:enchantment", definition().exclusiveSet(), b) || contains("minecraft:enchantment", other.definition().exclusiveSet(), a);
    }

    public boolean isTreasure() { return registries().isTagged("minecraft:enchantment", "minecraft:treasure", key.toString()); }

    public boolean isCursed() { return registries().isTagged("minecraft:enchantment", "minecraft:curse", key.toString()); }









    /** Paper: Registry.ENCHANTMENT 순서의 배열. */
    public static Enchantment[] values() { return BY_KEY.values().toArray(new Enchantment[0]); }

    /** @deprecated Paper CraftEnchantment.getName: 옛 Bukkit 이름(SHARPNESS → DAMAGE_ALL 등), 나머지는 키 대문자, minecraft 밖은 키 전체. */
    @Deprecated
    public String getName() {
        if (!key.getNamespace().equals(NamespacedKey.MINECRAFT)) return key.toString();
        String keyName = key.getKey().toUpperCase(Locale.ROOT);
        return switch (keyName) {
            case "PROTECTION" -> "PROTECTION_ENVIRONMENTAL";
            case "FIRE_PROTECTION" -> "PROTECTION_FIRE";
            case "FEATHER_FALLING" -> "PROTECTION_FALL";
            case "BLAST_PROTECTION" -> "PROTECTION_EXPLOSIONS";
            case "PROJECTILE_PROTECTION" -> "PROTECTION_PROJECTILE";
            case "RESPIRATION" -> "OXYGEN";
            case "AQUA_AFFINITY" -> "WATER_WORKER";
            case "SHARPNESS" -> "DAMAGE_ALL";
            case "SMITE" -> "DAMAGE_UNDEAD";
            case "BANE_OF_ARTHROPODS" -> "DAMAGE_ARTHROPODS";
            case "LOOTING" -> "LOOT_BONUS_MOBS";
            case "EFFICIENCY" -> "DIG_SPEED";
            case "UNBREAKING" -> "DURABILITY";
            case "FORTUNE" -> "LOOT_BONUS_BLOCKS";
            case "POWER" -> "ARROW_DAMAGE";
            case "PUNCH" -> "ARROW_KNOCKBACK";
            case "FLAME" -> "ARROW_FIRE";
            case "INFINITY" -> "ARROW_INFINITE";
            case "LUCK_OF_THE_SEA" -> "LUCK";
            default -> keyName;
        };
    }



    /**
     * 바닐라 Enchantment.getFullname: 설명 글에 색이 없으면 저주는 빨강·나머지는 회색, 레벨이 1 이 아니거나 최대 레벨이 1 이 아니면
     * 공백과 "enchantment.level.&lt;레벨&gt;" 을 붙인다.
     */
    public net.kyori.adventure.text.Component displayName(int level) {
        net.kyori.adventure.text.Component name = description().colorIfAbsent(isCursed() ? net.kyori.adventure.text.format.NamedTextColor.RED
                : net.kyori.adventure.text.format.NamedTextColor.GRAY);
        if (level != 1 || getMaxLevel() != 1) {
            name = name.append(net.kyori.adventure.text.Component.text(" ")).append(net.kyori.adventure.text.Component.translatable("enchantment.level." + level));
        }
        return name;
    }



    /** 바닐라 태그 minecraft:tradeable. */
    public boolean isTradeable() { return registries().isTagged("minecraft:enchantment", "minecraft:tradeable", key.toString()); }

    /** Paper: 마법 부여대·무작위 전리품·몹 장비·거래·거래 장비 태그 중 하나라도. */
    public boolean isDiscoverable() {
        for (String tag : new String[] {"minecraft:in_enchanting_table", "minecraft:on_random_loot", "minecraft:on_mob_spawn_equipment",
                "minecraft:tradeable", "minecraft:on_traded_equipment"}) {
            if (registries().isTagged("minecraft:enchantment", tag, key.toString())) return true;
        }
        return false;
    }



    /** @deprecated Paper: 적용 칸 묶음에 드는 칸. */
    @Deprecated
    public java.util.Set<org.bukkit.inventory.EquipmentSlot> getActiveSlots() {
        var groups = getActiveSlotGroups();
        java.util.Set<org.bukkit.inventory.EquipmentSlot> out = new java.util.HashSet<>();
        for (var slot : org.bukkit.inventory.EquipmentSlot.values()) {
            for (var g : groups) if (g.test(slot)) { out.add(slot); break; }
        }
        return out;
    }

    @Override
    public boolean equals(Object o) { return o instanceof Enchantment e && e.key.equals(key); }

    @Override
    public int hashCode() { return key.hashCode(); }

    @Override
    public String toString() { return "Enchantment[" + key + "]"; }

    /**
     * Provides protection against environmental damage
     */
    public static final Enchantment PROTECTION_ENVIRONMENTAL = new EnchantmentWrapper("protection");

    /**
     * Provides protection against fire damage
     */
    public static final Enchantment PROTECTION_FIRE = new EnchantmentWrapper("fire_protection");

    /**
     * Provides protection against fall damage
     */
    public static final Enchantment PROTECTION_FALL = new EnchantmentWrapper("feather_falling");

    /**
     * Provides protection against explosive damage
     */
    public static final Enchantment PROTECTION_EXPLOSIONS = new EnchantmentWrapper("blast_protection");

    /**
     * Provides protection against projectile damage
     */
    public static final Enchantment PROTECTION_PROJECTILE = new EnchantmentWrapper("projectile_protection");

    /**
     * Decreases the rate of air loss whilst underwater
     */
    public static final Enchantment OXYGEN = new EnchantmentWrapper("respiration");

    /**
     * Increases the speed at which a player may mine underwater
     */
    public static final Enchantment WATER_WORKER = new EnchantmentWrapper("aqua_affinity");

    /**
     * Increases damage against all targets
     */
    public static final Enchantment DAMAGE_ALL = new EnchantmentWrapper("sharpness");

    /**
     * Increases damage against undead targets
     */
    public static final Enchantment DAMAGE_UNDEAD = new EnchantmentWrapper("smite");

    /**
     * Increases damage against arthropod targets
     */
    public static final Enchantment DAMAGE_ARTHROPODS = new EnchantmentWrapper("bane_of_arthropods");

    /**
     * Provides a chance of gaining extra loot when killing monsters
     */
    public static final Enchantment LOOT_BONUS_MOBS = new EnchantmentWrapper("looting");

    /**
     * Increases the rate at which you mine/dig
     */
    public static final Enchantment DIG_SPEED = new EnchantmentWrapper("efficiency");

    /**
     * Decreases the rate at which a tool looses durability
     */
    public static final Enchantment DURABILITY = new EnchantmentWrapper("unbreaking");

    /**
     * Provides a chance of gaining extra loot when destroying blocks
     */
    public static final Enchantment LOOT_BONUS_BLOCKS = new EnchantmentWrapper("fortune");

    /**
     * Provides extra damage when shooting arrows from bows
     */
    public static final Enchantment ARROW_DAMAGE = new EnchantmentWrapper("power");

    /**
     * Provides a knockback when an entity is hit by an arrow from a bow
     */
    public static final Enchantment ARROW_KNOCKBACK = new EnchantmentWrapper("punch");

    /**
     * Sets entities on fire when hit by arrows shot from a bow
     */
    public static final Enchantment ARROW_FIRE = new EnchantmentWrapper("flame");

    /**
     * Provides infinite arrows when shooting a bow
     */
    public static final Enchantment ARROW_INFINITE = new EnchantmentWrapper("infinity");

    /**
     * Decreases odds of catching worthless junk
     */
    public static final Enchantment LUCK = new EnchantmentWrapper("luck_of_the_sea");

    private static final Map<NamespacedKey, Enchantment> byKey = new HashMap<NamespacedKey, Enchantment>();

    private static final Map<String, Enchantment> byName = new HashMap<String, Enchantment>();

    private static boolean acceptingNew = true;

    /**
     * Registers an enchantment with the given ID and object.
     * <p>
     * Generally not to be used from within a plugin.
     *
     * @param enchantment Enchantment to register
     */
    public static void registerEnchantment(@NotNull Enchantment enchantment) {
        if (byKey.containsKey(enchantment.key) || byName.containsKey(enchantment.getName())) {
            throw new IllegalArgumentException("Cannot set already-set enchantment");
        } else if (!isAcceptingRegistrations()) {
            throw new IllegalStateException("No longer accepting new enchantments (can only be done by the server implementation)");
        }

        byKey.put(enchantment.key, enchantment);
        byName.put(enchantment.getName(), enchantment);
    }

    /**
     * Checks if this is accepting Enchantment registrations.
     *
     * @return True if the server Implementation may add enchantments
     */
    public static boolean isAcceptingRegistrations() {
        return acceptingNew;
    }

    /**
     * Stops accepting any enchantment registrations
     */
    public static void stopAcceptingRegistrations() {
        acceptingNew = false;
    }
}

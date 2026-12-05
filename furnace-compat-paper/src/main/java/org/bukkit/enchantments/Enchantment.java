// 이 파일은 tools/compat/gen-bukkit-registries.py 가 만든다 — 손으로 고치지 않는다.
// 마법 부여 레지스트리 1.21.1. 상수 이름은 키를 대문자로 한 것이다.
package org.bukkit.enchantments;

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
public final class Enchantment implements Keyed {

    private static final Map<String, Enchantment> BY_KEY = new LinkedHashMap<>();

    public static final Enchantment AQUA_AFFINITY = create("aqua_affinity");
    public static final Enchantment BANE_OF_ARTHROPODS = create("bane_of_arthropods");
    public static final Enchantment BINDING_CURSE = create("binding_curse");
    public static final Enchantment BLAST_PROTECTION = create("blast_protection");
    public static final Enchantment BREACH = create("breach");
    public static final Enchantment CHANNELING = create("channeling");
    public static final Enchantment DENSITY = create("density");
    public static final Enchantment DEPTH_STRIDER = create("depth_strider");
    public static final Enchantment EFFICIENCY = create("efficiency");
    public static final Enchantment FEATHER_FALLING = create("feather_falling");
    public static final Enchantment FIRE_ASPECT = create("fire_aspect");
    public static final Enchantment FIRE_PROTECTION = create("fire_protection");
    public static final Enchantment FLAME = create("flame");
    public static final Enchantment FORTUNE = create("fortune");
    public static final Enchantment FROST_WALKER = create("frost_walker");
    public static final Enchantment IMPALING = create("impaling");
    public static final Enchantment INFINITY = create("infinity");
    public static final Enchantment KNOCKBACK = create("knockback");
    public static final Enchantment LOOTING = create("looting");
    public static final Enchantment LOYALTY = create("loyalty");
    public static final Enchantment LUCK_OF_THE_SEA = create("luck_of_the_sea");
    public static final Enchantment LURE = create("lure");
    public static final Enchantment MENDING = create("mending");
    public static final Enchantment MULTISHOT = create("multishot");
    public static final Enchantment PIERCING = create("piercing");
    public static final Enchantment POWER = create("power");
    public static final Enchantment PROJECTILE_PROTECTION = create("projectile_protection");
    public static final Enchantment PROTECTION = create("protection");
    public static final Enchantment PUNCH = create("punch");
    public static final Enchantment QUICK_CHARGE = create("quick_charge");
    public static final Enchantment RESPIRATION = create("respiration");
    public static final Enchantment RIPTIDE = create("riptide");
    public static final Enchantment SHARPNESS = create("sharpness");
    public static final Enchantment SILK_TOUCH = create("silk_touch");
    public static final Enchantment SMITE = create("smite");
    public static final Enchantment SOUL_SPEED = create("soul_speed");
    public static final Enchantment SWEEPING_EDGE = create("sweeping_edge");
    public static final Enchantment SWIFT_SNEAK = create("swift_sneak");
    public static final Enchantment THORNS = create("thorns");
    public static final Enchantment UNBREAKING = create("unbreaking");
    public static final Enchantment VANISHING_CURSE = create("vanishing_curse");
    public static final Enchantment WIND_BURST = create("wind_burst");

    private final NamespacedKey key;

    private Enchantment(NamespacedKey key) { this.key = key; }

    private static Enchantment create(String path) {
        Enchantment e = new Enchantment(NamespacedKey.minecraft(path));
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

    public int getWeight() { return definition().weight(); }

    public int getAnvilCost() { return definition().anvilCost(); }

    public int getMinModifiedCost(int level) { return definition().minCost().at(level); }

    public int getMaxModifiedCost(int level) { return definition().maxCost().at(level); }

    @Override
    public boolean equals(Object o) { return o instanceof Enchantment e && e.key.equals(key); }

    @Override
    public int hashCode() { return key.hashCode(); }

    @Override
    public String toString() { return "Enchantment[" + key + "]"; }
}

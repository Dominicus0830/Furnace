#!/usr/bin/env python3
"""Bukkit EntityType·Enchantment(org.bukkit.entity.EntityType, org.bukkit.enchantments.Enchantment)을 Furnace 레지스트리(1.21.1)에서 만든다.

  python3 tools/compat/gen-bukkit-registries.py

상수 이름은 레지스트리 키(minecraft:armor_stand)를 대문자로 바꾼 것(ARMOR_STAND)이다 — Material 과 같은 규칙(gen-bukkit-material.py).
Bukkit 의 옛 이름(DROPPED_ITEM·PRIMED_TNT·SPLASH_POTION 같은 이전 세대 이름)은 두지 않았다.
레지스트리가 바뀌면 다시 돌려 커밋한다. 호환 시험(RegistryValueTypesTest)이 어긋남을 잡는다.
"""
import os

here = os.path.dirname(os.path.abspath(__file__))
repo = os.path.join(here, "..", "..")
res = os.path.join(repo, "furnace-server", "src", "main", "resources", "registries")
src = os.path.join(repo, "furnace-compat-paper", "src", "main", "java")


def keys_of(path, registry=None):
    out = []
    with open(os.path.join(res, path), encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split()
            if registry is not None:
                if parts[0] != registry:
                    continue
                key = parts[1]
            else:
                key = parts[0]
            if key.startswith("minecraft:"):
                out.append(key[len("minecraft:"):])
    return sorted(set(out))


def write(rel, text):
    p = os.path.join(src, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


entities = keys_of("entity_types-1.20.1.txt")
# 살아 있는 종류(바닐라 클래스가 LivingEntity 하위) — 엔티티 데이터 주인 부류 표(바닐라 1.21.1 클래스 계층에서 뽑음)로 정한다.
living = set()
with open(os.path.join(repo, "furnace-server", "src", "main", "resources", "entity_data", "owners-1.20.1.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#") and "LivingEntity" in p[1:]:
            living.add(p[0][len("minecraft:"):])
# Paper EntityType 의 independent=false(isSpawnable 거짓) 종류. UNKNOWN 도 거짓.
NOT_SPAWNABLE = {"fishing_bobber", "player"}
# Paper EntityType 의 (클래스, 옛 typeId) — entity-type-classes-1.20.1.txt (Paper 소스에서 뽑은 표).
classes = {}
with open(os.path.join(here, "entity-type-classes-1.20.1.txt"), encoding="utf-8") as f:
    for line in f:
        p = line.split()
        if p and not p[0].startswith("#"):
            classes[p[0]] = (p[1], p[2])
assert set(classes) == set(entities), set(classes) ^ set(entities)
def entry(n):
    c, i = classes[n]
    return "    %s(\"%s\", %s.class, %s%s)" % (n.upper(), n, c, i, ", false" if n in NOT_SPAWNABLE else "")
lines = ",\n".join(entry(n) for n in entities)
write("org/bukkit/entity/EntityType.java", """// 이 파일은 tools/compat/gen-bukkit-registries.py 가 만든다 — 손으로 고치지 않는다.
// 엔티티 종류 레지스트리 1.21.1. 상수 이름은 키를 대문자로 한 것이다(Bukkit 의 옛 별칭은 두지 않았다).
package org.bukkit.entity;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.minecart.*;

public enum EntityType implements Keyed, org.bukkit.Translatable, net.kyori.adventure.translation.Translatable {
%s,
    /** 알 수 없는 종류(Bukkit 과 같은 자리). 키는 없다. */
    UNKNOWN(null, null, -1, false);

    private static final Map<String, EntityType> BY_KEY = new HashMap<>();
    private static final Map<Short, EntityType> BY_ID = new HashMap<>();

    private final Class<? extends Entity> clazz;
    private final short typeId;
    private final boolean living, spawnable;

    EntityType(String name, Class<? extends Entity> clazz, int typeId) {
        this(name, clazz, typeId, true);
    }

    EntityType(String name, Class<? extends Entity> clazz, int typeId, boolean spawnable) {
        this.clazz = clazz;
        this.typeId = (short) typeId;
        this.spawnable = spawnable;
        this.living = clazz != null && LivingEntity.class.isAssignableFrom(clazz);
    }

    /** 이 종류의 Bukkit 엔티티 인터페이스(UNKNOWN 은 null). */
    public Class<? extends Entity> getEntityClass() { return clazz; }

    /** 옛 숫자 번호(Paper 표 그대로, 없으면 -1). */
    @Deprecated
    public short getTypeId() { return typeId; }

    /** 옛 숫자 번호로 찾는다. 없으면 null. */
    @Deprecated
    public static EntityType fromId(int id) {
        if (id > Short.MAX_VALUE) return null;
        return BY_ID.get((short) id);
    }

    @Override
    public String translationKey() {
        if (this == UNKNOWN) throw new IllegalArgumentException("UNKNOWN entities do not have translation keys");
        return Bukkit.getUnsafe().getTranslationKey(this);
    }

    @Override
    @Deprecated(forRemoval = true)
    public String getTranslationKey() { return Bukkit.getUnsafe().getTranslationKey(this); }

    /** 살아 있는 엔티티(LivingEntity) 종류인가. UNKNOWN 은 false. */
    public boolean isAlive() { return living; }

    /** 서버가 따로 만들어 낼 수 있는 종류인가(Paper: 낚시찌·플레이어·UNKNOWN 만 false). */
    public boolean isSpawnable() { return spawnable; }

    static {
        for (EntityType t : values()) {
            if (t != UNKNOWN) BY_KEY.put(t.name().toLowerCase(Locale.ROOT), t);
            if (t.typeId > 0) BY_ID.put(t.typeId, t);
        }
    }

    /** 키가 없는 UNKNOWN 은 NullPointerException 이 아니라 IllegalArgumentException(Bukkit 과 같다). */
    @Override
    public NamespacedKey getKey() {
        if (this == UNKNOWN) throw new IllegalArgumentException("UNKNOWN has no key");
        return NamespacedKey.minecraft(name().toLowerCase(Locale.ROOT));
    }

    /** Paper 1.21.1: Bukkit.getUnsafe().hasDefaultEntityAttributes(key) 로 넘긴다(UNKNOWN 은 키가 없어 null — Paper 도 그 값을 그대로 넘긴다). */
    public boolean hasDefaultAttributes() {
        return org.bukkit.Bukkit.getUnsafe().hasDefaultEntityAttributes(this == UNKNOWN ? null : getKey());
    }

    /** Paper 1.21.1: Bukkit.getUnsafe().getDefaultEntityAttributes(key) — 기본 속성이 없으면 IllegalArgumentException. */
    public org.bukkit.attribute.Attributable getDefaultAttributes() {
        return org.bukkit.Bukkit.getUnsafe().getDefaultEntityAttributes(this == UNKNOWN ? null : getKey());
    }

    /** Paper 1.21.1: Bukkit.getDataPackManager().isEnabledByFeature(this, world). */
    public boolean isEnabledByFeature(org.bukkit.World world) {
        return org.bukkit.Bukkit.getDataPackManager().isEnabledByFeature(this, world);
    }

    /** Bukkit 옛 이름(키의 경로 부분, 예 "zombie"). UNKNOWN 은 null. 패킷 라이브러리가 NMS 종류와 잇는 데 쓴다. */
    @Deprecated
    public String getName() { return this == UNKNOWN ? null : name().toLowerCase(Locale.ROOT); }

    /** 옛 이름("zombie")으로 찾는다. 없으면 null. */
    @Deprecated
    public static EntityType fromName(String name) { return name == null ? null : BY_KEY.get(name.toLowerCase(Locale.ROOT)); }

    /** "minecraft:zombie"·"zombie"·"ZOMBIE" 로 찾는다. 없으면 null. */
    public static EntityType fromKey(String key) {
        if (key == null) return null;
        String k = key.strip().toLowerCase(Locale.ROOT);
        if (k.startsWith("minecraft:")) k = k.substring("minecraft:".length());
        return BY_KEY.get(k);
    }
}
""" % lines)

ench = keys_of("1.21.1.txt", "minecraft:enchantment")
consts = "\n".join("    public static final Enchantment %s = create(\"%s\");" % (n.upper(), n) for n in ench)
write("org/bukkit/enchantments/Enchantment.java", """// 이 파일은 tools/compat/gen-bukkit-registries.py 가 만든다 — 손으로 고치지 않는다.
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
public class Enchantment implements Keyed {

    private static final Map<String, Enchantment> BY_KEY = new LinkedHashMap<>();

%s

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
""" % consts)
print("entities:", len(entities), "enchantments:", len(ench))

// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package org.bukkit.craftbukkit.entity;

import org.bukkit.entity.Cow;

/** COW 의 감싸개(Paper CraftCow 이름·상위). */
public class CraftCow extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Cow {

    public CraftCow(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCow(server, entity)}. */
    public CraftCow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Cow entity) { super(server, entity); }

    // 서버 Cow 에는 아직 변종 상태가 없다(animal 묶음 몫) — 늘 temperate 로 읽고, 바꾸기는 지원 안 함으로 알린다.
    @Override
    public Cow.Variant getVariant() { return Cow.Variant.TEMPERATE; }

    @Override
    public void setVariant(Cow.Variant variant) {
        throw new UnsupportedOperationException("Furnace does not support Cow#setVariant yet");
    }

    /** Paper CraftCow.CraftVariant. */
    public static class CraftVariant implements Cow.Variant {
        private final org.bukkit.NamespacedKey key;
        public CraftVariant(org.bukkit.NamespacedKey key) { this.key = key; }
        @Override public org.bukkit.NamespacedKey getKey() { return key; }
        @Override public String toString() { return key.toString(); }
        @Override public boolean equals(Object o) { return this == o || o instanceof CraftVariant v && key.equals(v.key); }
        @Override public int hashCode() { return key.hashCode(); }
    }
}

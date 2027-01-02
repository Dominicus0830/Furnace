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
    public static class CraftVariant extends io.papermc.paper.registry.HolderableBase<Object> implements Cow.Variant {
        private CraftVariant(org.bukkit.NamespacedKey key) { super(key); }

        /** 키만 아는 값(서버에 이 변종 상태가 아직 없다). */
        public static CraftVariant of(org.bukkit.NamespacedKey key) { return new CraftVariant(key); }
    }
}

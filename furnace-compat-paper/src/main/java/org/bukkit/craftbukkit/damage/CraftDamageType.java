package org.bukkit.craftbukkit.damage;

import org.bukkit.NamespacedKey;
import org.bukkit.damage.DamageEffect;
import org.bukkit.damage.DamageScaling;
import org.bukkit.damage.DamageType;
import org.bukkit.damage.DeathMessageType;
import org.domi.furnace.compat.paper.DamageTypeTable;

/** Paper CraftDamageType: 바닐라 damage_type 하나(키·번역 키·크기 조절·효과·사망 메시지·탈진). */
public class CraftDamageType implements DamageType, org.bukkit.craftbukkit.util.Handleable<DamageTypeTable.Row> {

    private final NamespacedKey key;
    private final DamageTypeTable.Row row;

    public CraftDamageType(NamespacedKey key, DamageTypeTable.Row row) {
        this.key = key;
        this.row = row;
    }

    public static CraftDamageType of(NamespacedKey key) {
        return new CraftDamageType(key, DamageTypeTable.row(key.getKey()));
    }

    @Override public String getTranslationKey() { return row.msgId(); }

    @Override public DamageScaling getDamageScaling() { return DamageScaling.valueOf(row.scaling()); }

    @Override public DamageEffect getDamageEffect() { return CraftDamageEffect.getById(row.effects().toLowerCase(java.util.Locale.ROOT)); }

    @Override public DeathMessageType getDeathMessageType() { return DeathMessageType.valueOf(row.deathMessageType()); }

    @Override public float getExhaustion() { return row.exhaustion(); }

    @Override public NamespacedKey getKey() { return key; }

    @Override public DamageTypeTable.Row getHandle() { return row; }

    @Override
    public String toString() {
        return "CraftDamageType{key=" + getKey() + ",damageScaling=" + getDamageScaling() + ",damageEffect=" + getDamageEffect() + ",deathMessageType=" + getDeathMessageType() + ",exhaustion=" + getExhaustion() + "}";
    }
}

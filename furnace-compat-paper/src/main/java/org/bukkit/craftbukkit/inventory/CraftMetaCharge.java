package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.FireworkEffectMeta;

/** 폭죽 별: 효과 하나(Explosion). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaCharge extends CraftMetaItem implements FireworkEffectMeta {

    static final ItemMetaKey EXPLOSION = new ItemMetaKey("Explosion", "firework-effect");

    private FireworkEffect effect;

    CraftMetaCharge(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaCharge other) effect = other.effect;
    }

    CraftMetaCharge(Map<String, Object> map) {
        super(map);
        effect = SerializableMeta.getObject(FireworkEffect.class, map, EXPLOSION.BUKKIT, true);
    }

    CraftMetaCharge(CompoundTag tag) {
        super(tag);
        if (!tag.contains(EXPLOSION.NBT)) return;
        try {
            effect = CraftMetaFirework.getEffect(tag.getCompound(EXPLOSION.NBT));
        } catch (IllegalArgumentException unknown) {
            // 모르는 모양·범위를 넘는 색이면 효과가 없는 것으로 본다
        }
    }

    @Override
    public void setEffect(FireworkEffect effect) { this.effect = effect; }

    @Override
    public boolean hasEffect() { return effect != null; }

    @Override
    public FireworkEffect getEffect() { return effect; }

    @Override
    void applyToItem(CompoundTag itemTag) {
        super.applyToItem(itemTag);
        if (hasEffect()) itemTag.put(EXPLOSION.NBT, CraftMetaFirework.getExplosion(effect));
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.FIREWORK_STAR; }

    @Override
    boolean isEmpty() { return super.isEmpty() && !hasChargeMeta(); }

    boolean hasChargeMeta() { return hasEffect(); }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaCharge that) || Objects.equals(effect, that.effect));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaCharge || !hasChargeMeta()); }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasEffect() ? CraftMetaCharge.class.hashCode() ^ (61 * hash + effect.hashCode()) : hash;
    }

    @Override
    public CraftMetaCharge clone() { return (CraftMetaCharge) super.clone(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasEffect()) builder.put(EXPLOSION.BUKKIT, effect);
        return builder;
    }
}

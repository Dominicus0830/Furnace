// Bukkit FireworkEffectMeta(폭죽 별, Paper FIREWORK_EFFECT) — 효과 하나는 minecraft:firework_explosion 컴포넌트에서 읽고 쓴다.
package org.bukkit.craftbukkit.inventory;

import java.util.EnumSet;
import java.util.Map;
import org.bukkit.FireworkEffect;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.FireworkEffectMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.FireworkExplosions;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaCharge extends CraftMetaItem implements FireworkEffectMeta {

    static final String EXPLOSION = "minecraft:firework_explosion";

    CraftMetaCharge(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) {
        super(work, flags, pdc);
    }

    @Override
    MetaKind kind() { return MetaKind.FIREWORK_EFFECT; }

    @Override
    public void setEffect(FireworkEffect effect) {
        if (effect == null) clearComponent(EXPLOSION);
        else setComponent(EXPLOSION, Snbt.write(FireworkExplosions.write(effect)));
    }

    @Override
    public boolean hasEffect() { return work.components().containsKey(EXPLOSION); }

    @Override
    public FireworkEffect getEffect() {
        String raw = work.components().get(EXPLOSION);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? FireworkExplosions.read(c) : null;
    }

    @Override
    public CraftMetaCharge clone() { return (CraftMetaCharge) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        FireworkEffect e = getEffect();
        if (e != null) out.put("firework-effect", e);
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        Object e = map.get("firework-effect");
        if (e == null) return;
        if (!(e instanceof FireworkEffect fe)) throw new IllegalArgumentException("firework-effect(" + e + ") is not a valid " + FireworkEffect.class);
        setEffect(fe);
    }
}

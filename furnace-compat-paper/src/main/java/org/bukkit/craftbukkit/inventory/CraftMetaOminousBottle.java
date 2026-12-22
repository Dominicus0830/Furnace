// Paper 1.21.1 CraftMetaOminousBottle — minecraft:ominous_bottle_amplifier(0~4).
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.Map;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.OminousBottleMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaOminousBottle extends CraftMetaItem implements OminousBottleMeta {

    CraftMetaOminousBottle(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.OMINOUS_BOTTLE; }

    static final String COMPONENT = "minecraft:ominous_bottle_amplifier";

    @Override
    public boolean hasAmplifier() { return work.components().containsKey(COMPONENT); }

    @Override
    public int getAmplifier() {
        Preconditions.checkState(hasAmplifier(), "'ominous_bottle_amplifier' data component is absent. Check hasAmplifier first!");
        return Integer.parseInt(work.components().get(COMPONENT));
    }

    @Override
    public void setAmplifier(int amplifier) {
        Preconditions.checkArgument(0 <= amplifier && amplifier <= 4, "Amplifier must be in range [0, 4]");
        setComponent(COMPONENT, Integer.toString(amplifier));
    }

    @Override
    public CraftMetaOminousBottle clone() { return (CraftMetaOminousBottle) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasAmplifier()) out.put("ominous-bottle-amplifier", getAmplifier());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("ominous-bottle-amplifier") instanceof Integer v) setAmplifier(v);
    }
}

// Paper 1.21.1 CraftMetaArmorStand — 놓을 거치대의 상태는 minecraft:entity_data 의 Invisible·NoBasePlate·ShowArms·Small·Marker.
package org.bukkit.craftbukkit.inventory;

import com.destroystokyo.paper.inventory.meta.ArmorStandMeta;
import java.util.EnumSet;
import java.util.Map;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaArmorStand extends CraftMetaItem implements ArmorStandMeta {

    CraftMetaArmorStand(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.ARMOR_STAND; }

    private static final String DATA = "minecraft:entity_data";

    private static final String[][] KEYS = {{"Invisible", "invisible"}, {"NoBasePlate", "no-base-plate"}, {"ShowArms", "show-arms"},
            {"Small", "small"}, {"Marker", "marker"}};

    private NbtCompound data() {
        String raw = work.components().get(DATA);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : new NbtCompound();
    }

    private boolean flag(String tag) { return data().contains(tag) && data().getInt(tag) != 0; }

    private void setFlag(String tag, boolean value) {
        NbtCompound c = data();
        if (!c.contains("id")) c.putString("id", "minecraft:armor_stand");
        setComponent(DATA, Snbt.write(c.putByte(tag, (byte) (value ? 1 : 0))));
    }

    @Override public boolean isInvisible() { return flag("Invisible"); }
    @Override public boolean hasNoBasePlate() { return flag("NoBasePlate"); }
    @Override public boolean shouldShowArms() { return flag("ShowArms"); }
    @Override public boolean isSmall() { return flag("Small"); }
    @Override public boolean isMarker() { return flag("Marker"); }

    @Override public void setInvisible(boolean invisible) { setFlag("Invisible", invisible); }
    @Override public void setNoBasePlate(boolean noBasePlate) { setFlag("NoBasePlate", noBasePlate); }
    @Override public void setShowArms(boolean showArms) { setFlag("ShowArms", showArms); }
    @Override public void setSmall(boolean small) { setFlag("Small", small); }
    @Override public void setMarker(boolean marker) { setFlag("Marker", marker); }

    @Override
    public CraftMetaArmorStand clone() { return (CraftMetaArmorStand) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        for (String[] key : KEYS) {
            if (flag(key[0])) out.put(key[1], true);
        }
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        for (String[] key : KEYS) {
            if (map.get(key[1]) instanceof Boolean v) setFlag(key[0], v);
        }
    }
}

// Paper 1.21.1 CraftMetaMusicInstrument — 염소 뿔 소리는 minecraft:instrument.
package org.bukkit.craftbukkit.inventory;

import java.util.EnumSet;
import java.util.Map;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaMusicInstrument extends CraftMetaItem implements MusicInstrumentMeta {

    CraftMetaMusicInstrument(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.MUSIC_INSTRUMENT; }

    static final String COMPONENT = "minecraft:instrument";

    @Override
    public MusicInstrument getInstrument() {
        String raw = work.components().get(COMPONENT);
        if (raw == null || !(Snbt.parse(raw) instanceof String key)) return null;
        return Registry.INSTRUMENT.get(NamespacedKey.fromString(key));
    }

    public boolean hasInstrument() { return getInstrument() != null; }

    @Override
    public void setInstrument(MusicInstrument instrument) {
        if (instrument == null) clearComponent(COMPONENT);
        else setComponent(COMPONENT, Snbt.write(instrument.getKey().toString()));
    }

    @Override
    public CraftMetaMusicInstrument clone() { return (CraftMetaMusicInstrument) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasInstrument()) out.put("instrument", getInstrument().getKey().toString());
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("instrument") instanceof String key) setInstrument(Registry.INSTRUMENT.get(NamespacedKey.fromString(key)));
    }
}

package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.Material;
import org.bukkit.MusicInstrument;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.MusicInstrumentMeta;

/** 염소 뿔: 소리(instrument). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaMusicInstrument extends CraftMetaItem implements MusicInstrumentMeta {

    static final ItemMetaKey GOAT_HORN_INSTRUMENT = new ItemMetaKey("instrument");

    private MusicInstrument instrument;

    CraftMetaMusicInstrument(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaMusicInstrument other) instrument = other.instrument;
    }

    CraftMetaMusicInstrument(CompoundTag tag) {
        super(tag);
        if (tag.contains(GOAT_HORN_INSTRUMENT.NBT)) instrument = instrument(tag.getString(GOAT_HORN_INSTRUMENT.NBT));
    }

    CraftMetaMusicInstrument(Map<String, Object> map) {
        super(map);
        String name = SerializableMeta.getString(map, GOAT_HORN_INSTRUMENT.BUKKIT, true);
        if (name != null) instrument = instrument(name);
    }

    private static MusicInstrument instrument(String name) {
        NamespacedKey key = NamespacedKey.fromString(name);
        return key == null ? null : Registry.INSTRUMENT.get(key);
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (instrument != null) tag.putString(GOAT_HORN_INSTRUMENT.NBT, instrument.getKey().toString());
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.GOAT_HORN; }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaMusicInstrument that) || instrument == that.instrument);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaMusicInstrument || isInstrumentEmpty()); }

    @Override
    boolean isEmpty() { return super.isEmpty() && isInstrumentEmpty(); }

    boolean isInstrumentEmpty() { return instrument == null; }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return hasInstrument() ? CraftMetaMusicInstrument.class.hashCode() ^ (61 * hash + instrument.hashCode()) : hash;
    }

    @Override
    public CraftMetaMusicInstrument clone() { return (CraftMetaMusicInstrument) super.clone(); }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasInstrument()) builder.put(GOAT_HORN_INSTRUMENT.BUKKIT, instrument.getKey().toString());
        return builder;
    }

    @Override
    public MusicInstrument getInstrument() { return instrument; }

    /** Paper 구현에 있는 메서드(API 에는 없다). */
    public boolean hasInstrument() { return instrument != null; }

    @Override
    public void setInstrument(MusicInstrument instrument) { this.instrument = instrument; }
}

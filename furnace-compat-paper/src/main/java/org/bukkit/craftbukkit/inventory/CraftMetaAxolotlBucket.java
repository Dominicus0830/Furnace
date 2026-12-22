// Paper 1.21.1 CraftMetaAxolotlBucket — 변종은 minecraft:bucket_entity_data 의 Variant.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.Map;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.entity.Axolotl;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.AxolotlBucketMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
public class CraftMetaAxolotlBucket extends CraftMetaItem implements AxolotlBucketMeta {

    CraftMetaAxolotlBucket(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.AXOLOTL_BUCKET; }

    private static final String TAG = "Variant";

    static final String BUCKET_DATA = "minecraft:bucket_entity_data";

    private NbtCompound bucketData() {
        String raw = work.components().get(BUCKET_DATA);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : new NbtCompound();
    }

    private void storeVariant(int variant) { setComponent(BUCKET_DATA, Snbt.write(bucketData().putInt(TAG, variant))); }

    @Override
    public boolean hasVariant() { return bucketData().contains(TAG); }

    @Override
    public Axolotl.Variant getVariant() {
        Preconditions.checkState(hasVariant(), "Variant is absent, check hasVariant first!");
        return Axolotl.Variant.values()[bucketData().getInt(TAG)];
    }

    @Override
    public void setVariant(Axolotl.Variant variant) {
        Preconditions.checkArgument(variant != null, "Variant cannot be null!");
        storeVariant(variant.ordinal());
    }

    @Override
    public CraftMetaAxolotlBucket clone() { return (CraftMetaAxolotlBucket) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasVariant()) out.put("axolotl-variant", bucketData().getInt(TAG));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("axolotl-variant") instanceof Integer v) storeVariant(v);
    }
}

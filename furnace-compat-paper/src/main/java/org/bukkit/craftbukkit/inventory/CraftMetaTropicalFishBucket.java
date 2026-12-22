// Paper 1.21.1 CraftMetaTropicalFishBucket — 모양은 minecraft:bucket_entity_data 의 BucketVariantTag.
package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.Map;
import org.bukkit.DyeColor;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.entity.CraftTropicalFish;
import org.bukkit.entity.TropicalFish;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.TropicalFishBucketMeta;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.Snbt;
import org.domi.furnace.compat.paper.ItemPdc;
import org.domi.furnace.compat.paper.MetaKind;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaTropicalFishBucket extends CraftMetaItem implements TropicalFishBucketMeta {

    CraftMetaTropicalFishBucket(ItemStack work, EnumSet<ItemFlag> flags, ItemPdc pdc) { super(work, flags, pdc); }

    @Override
    MetaKind kind() { return MetaKind.TROPICAL_FISH_BUCKET; }

    private static final String TAG = "BucketVariantTag";

    static final String BUCKET_DATA = "minecraft:bucket_entity_data";

    private NbtCompound bucketData() {
        String raw = work.components().get(BUCKET_DATA);
        return raw != null && Snbt.parse(raw) instanceof NbtCompound c ? c : new NbtCompound();
    }

    private void storeVariant(int variant) { setComponent(BUCKET_DATA, Snbt.write(bucketData().putInt(TAG, variant))); }

    @Override
    public boolean hasVariant() { return bucketData().contains(TAG); }

    private int variant() {
        Preconditions.checkState(hasVariant(), "This bucket doesn't have variant, check hasVariant first!");
        return bucketData().getInt(TAG);
    }

    /** 변종을 아직 안 정했으면 0 에서 시작한다(Paper). */
    private void ensureVariant() {
        if (!hasVariant()) storeVariant(0);
    }

    @Override
    public DyeColor getPatternColor() { return CraftTropicalFish.getPatternColor(variant()); }

    @Override
    public void setPatternColor(DyeColor color) {
        ensureVariant();
        storeVariant(CraftTropicalFish.getData(color, getBodyColor(), getPattern()));
    }

    @Override
    public DyeColor getBodyColor() { return CraftTropicalFish.getBodyColor(variant()); }

    @Override
    public void setBodyColor(DyeColor color) {
        ensureVariant();
        storeVariant(CraftTropicalFish.getData(getPatternColor(), color, getPattern()));
    }

    @Override
    public TropicalFish.Pattern getPattern() { return CraftTropicalFish.getPattern(variant()); }

    @Override
    public void setPattern(TropicalFish.Pattern pattern) {
        ensureVariant();
        storeVariant(CraftTropicalFish.getData(getPatternColor(), getBodyColor(), pattern));
    }

    @Override
    public CraftMetaTropicalFishBucket clone() { return (CraftMetaTropicalFishBucket) super.clone(); }

    @Override
    void serializeKind(Map<String, Object> out) {
        if (hasVariant()) out.put("fish-variant", bucketData().getInt(TAG));
    }

    @Override
    void deserializeKind(Map<String, Object> map) {
        if (map.get("fish-variant") instanceof Integer v) storeVariant(v);
    }
}

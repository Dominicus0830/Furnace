package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.Banner;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.block.CraftBlockEntityState;
import org.bukkit.craftbukkit.block.CraftBlockStates;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.domi.furnace.compat.paper.MetaKind;

/** 놓으면 블록 엔티티가 되는 아이템: 그 값(BlockEntityTag)을 통째로 든다. 방패는 현수막 값으로 본다. */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaBlockState extends CraftMetaItem implements BlockStateMeta {

    static final ItemMetaKey BLOCK_ENTITY_TAG = new ItemMetaKey("BlockEntityTag");

    final Material material;
    CompoundTag blockEntityTag;

    /** 다른 재료의 메타에서 옮기면 블록 값은 따라오지 않는다. */
    CraftMetaBlockState(CraftMetaItem meta, Material material) {
        super(meta);
        this.material = material;
        blockEntityTag = meta instanceof CraftMetaBlockState other && other.material == material ? other.blockEntityTag : null;
    }

    CraftMetaBlockState(CompoundTag tag, Material material) {
        super(tag);
        this.material = material;
        if (tag.contains(BLOCK_ENTITY_TAG.NBT, Tag.TAG_COMPOUND)) blockEntityTag = tag.getCompound(BLOCK_ENTITY_TAG.NBT).copy();
    }

    CraftMetaBlockState(Map<String, Object> map) {
        super(map);
        Material m = Material.getMaterial(SerializableMeta.getString(map, "blockMaterial", true));
        material = m != null ? m : Material.AIR;
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (blockEntityTag != null) tag.put(BLOCK_ENTITY_TAG.NBT, blockEntityTag);
    }

    @Override
    void deserializeInternal(CompoundTag tag, Object context) {
        super.deserializeInternal(tag, context);
        if (tag.contains(BLOCK_ENTITY_TAG.NBT, Tag.TAG_COMPOUND)) blockEntityTag = tag.getCompound(BLOCK_ENTITY_TAG.NBT);
    }

    @Override
    void serializeInternal(Map<String, Tag> internalTags) {
        if (blockEntityTag != null) internalTags.put(BLOCK_ENTITY_TAG.NBT, blockEntityTag);
    }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        return builder.put("blockMaterial", material.name());
    }

    @Override
    int applyHash() {
        int hash = super.applyHash();
        return blockEntityTag != null ? CraftMetaBlockState.class.hashCode() ^ (61 * hash + blockEntityTag.hashCode()) : hash;
    }

    @Override
    public boolean equalsCommon(CraftMetaItem meta) {
        return super.equalsCommon(meta) && (!(meta instanceof CraftMetaBlockState that) || Objects.equals(blockEntityTag, that.blockEntityTag));
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaBlockState || blockEntityTag == null); }

    @Override
    boolean isEmpty() { return super.isEmpty() && blockEntityTag == null; }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.BLOCK_STATE; }

    @Override
    public CraftMetaBlockState clone() {
        CraftMetaBlockState c = (CraftMetaBlockState) super.clone();
        if (blockEntityTag != null) c.blockEntityTag = blockEntityTag.copy();
        return c;
    }

    @Override
    public boolean hasBlockState() { return blockEntityTag != null; }

    /** 이 아이템이 나타내는 블록(방패는 바탕색의 현수막). */
    private Material stateMaterial() { return material != Material.SHIELD ? material : shieldToBannerHack(blockEntityTag); }

    @Override
    public BlockState getBlockState() {
        Material block = stateMaterial();
        if (blockEntityTag != null) {   // 이름이 재료와 다른 블록 엔티티는 Paper 처럼 종류를 적어 둔다
            if (material == Material.SHIELD) blockEntityTag.putString("id", "minecraft:banner");
            else if (material == Material.BEE_NEST || material == Material.BEEHIVE) blockEntityTag.putString("id", "minecraft:beehive");
            else if (material.name().endsWith("SHULKER_BOX")) blockEntityTag.putString("id", "minecraft:shulker_box");
        }
        return CraftBlockStates.getBlockState(net.minecraft.core.BlockPos.ZERO, block, blockEntityTag);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState blockState) {
        Preconditions.checkArgument(blockState != null, "blockState must not be null");
        Class<?> wanted = CraftBlockStates.getBlockState(net.minecraft.core.BlockPos.ZERO, stateMaterial(), null).getClass();
        Preconditions.checkArgument(wanted == blockState.getClass() && blockState instanceof CraftBlockEntityState, "Invalid blockState for " + material);
        blockEntityTag = ((CraftBlockEntityState) blockState).getSnapshotNBT();
        if (material == Material.SHIELD) blockEntityTag.putInt(CraftMetaBanner.BASE.NBT, ((Banner) blockState).getBaseColor().getWoolData());
    }

    @SuppressWarnings("deprecation")
    private static Material shieldToBannerHack(CompoundTag tag) {
        if (tag == null || !tag.contains(CraftMetaBanner.BASE.NBT, Tag.TAG_INT)) return Material.WHITE_BANNER;
        int color = tag.getInt(CraftMetaBanner.BASE.NBT);
        if (color < 0 || color > 15) throw new IllegalArgumentException("Unknown banner colour");
        return Material.valueOf(DyeColor.getByWoolData((byte) color).name() + "_BANNER");
    }
}

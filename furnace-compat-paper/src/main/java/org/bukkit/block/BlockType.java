package org.bukkit.block;

import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.Translatable;
import org.bukkit.block.data.BlockData;

/**
 * 블록 종류(Paper 1.21.1 BlockType). 호환 계층은 레지스트리 키·태그 API(RegistryKey.BLOCK, BlockTypeKeys)가 쓰는 만큼만 둔다:
 * 키와 대응하는 {@link Material}. 상수(BlockType.STONE …)는 없다 — 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다.
 */
public interface BlockType extends Keyed, Translatable, net.kyori.adventure.translation.Translatable, io.papermc.paper.world.flag.FeatureDependant {

    /** 대응하는 재료. */
    Material asMaterial();

    /** Paper: 이 월드에서 기능 플래그로 켜져 있는가. */
    default boolean isEnabledByFeature(org.bukkit.World world) { return org.bukkit.Bukkit.getDataPackManager().isEnabledByFeature(this, world); }

    /** Paper: 대응하는 아이템 종류가 있는가(AIR 는 있다). */
    default boolean hasItemType() { return asMaterial().isItem(); }

    /** Paper: 대응하는 아이템 종류. 없으면 IllegalArgumentException("The block type %s has no corresponding item type"). */
    default org.bukkit.inventory.ItemType getItemType() {
        com.google.common.base.Preconditions.checkArgument(hasItemType(), "The block type %s has no corresponding item type", getKey());
        return asMaterial().asItemType();
    }

    /** Paper: 기본 상태의 블록 데이터. */
    default BlockData createBlockData() { return asMaterial().createBlockData(); }

    /** Paper: 속성 문자열("[facing=north]" 꼴)을 적용한 블록 데이터(null 이면 기본 상태). */
    default BlockData createBlockData(String data) { return data == null ? createBlockData() : asMaterial().createBlockData(data); }

    /** Paper: 블록 데이터의 형을 아는 종류로 본다. */
    Typed<BlockData> typed();

    /** Paper: 이 종류의 블록 데이터가 그 형이면 그 형으로, 아니면 IllegalArgumentException. */
    <B extends BlockData> Typed<B> typed(Class<B> blockDataType);

    /** Paper: 이 종류의 블록 데이터 인터페이스(계단이면 Stairs). */
    Class<? extends BlockData> getBlockDataClass();

    default boolean isSolid() { return asMaterial().isSolid(); }

    default boolean isAir() { return asMaterial().isAir(); }

    default boolean isFlammable() { return asMaterial().isFlammable(); }

    default boolean isBurnable() { return asMaterial().isBurnable(); }

    default boolean isOccluding() { return asMaterial().isOccluding(); }

    default boolean hasGravity() { return asMaterial().hasGravity(); }

    default boolean isInteractable() { return asMaterial().isInteractable(); }

    default boolean hasCollision() { return asMaterial().isCollidable(); }

    default float getHardness() { return asMaterial().getHardness(); }

    default float getBlastResistance() { return asMaterial().getBlastResistance(); }

    default float getSlipperiness() { return asMaterial().getSlipperiness(); }

    @Override
    default String getTranslationKey() { return asMaterial().getBlockTranslationKey(); }

    @Override
    default String translationKey() { return getTranslationKey(); }

    /** 블록 데이터의 형을 아는 블록 종류. */
    interface Typed<B extends BlockData> extends BlockType {

        @Override
        Class<B> getBlockDataClass();

        @Override
        B createBlockData();

        @Override
        B createBlockData(String data);

        /** 기본 상태를 만들어 consumer 에 넘긴 뒤 돌려준다. */
        B createBlockData(java.util.function.Consumer<? super B> consumer);
    }
}

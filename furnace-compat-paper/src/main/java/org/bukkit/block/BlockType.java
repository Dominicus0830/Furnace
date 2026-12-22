package org.bukkit.block;

import org.bukkit.Keyed;
import org.bukkit.Material;

/**
 * 블록 종류(Paper 1.21.1 BlockType). 호환 계층은 레지스트리 키·태그 API(RegistryKey.BLOCK, BlockTypeKeys)가 쓰는 만큼만 둔다:
 * 키와 대응하는 {@link Material}. 상수(BlockType.STONE …)·블록 속성 메서드는 없다 — 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다.
 */
public interface BlockType extends Keyed {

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
    default org.bukkit.block.data.BlockData createBlockData() { return asMaterial().createBlockData(); }

    /** Paper: 속성 문자열("[facing=north]" 꼴)을 적용한 블록 데이터(null 이면 기본 상태). */
    default org.bukkit.block.data.BlockData createBlockData(String data) { return data == null ? createBlockData() : asMaterial().createBlockData(data); }

    /** Paper: 기본 상태를 만들어 consumer 에 넘긴 뒤 돌려준다(consumer 는 null 이어도 된다). */
    default org.bukkit.block.data.BlockData createBlockData(java.util.function.Consumer<? super org.bukkit.block.data.BlockData> consumer) {
        org.bukkit.block.data.BlockData d = createBlockData();
        if (consumer != null) consumer.accept(d);
        return d;
    }
}

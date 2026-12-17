package net.minecraft.world.item;

/**
 * 염료 아이템(손 조각 — 머리·생성자는 shim 생성기가 붙인다). 바닐라 {@code ITEM_BY_COLOR} 는 DyeItem 생성자가 채우지만 아이템 객체는 아이템 표가
 * ShimCtor 로 만들어 생성자가 돌지 않는다 — {@code byColor} 는 바닐라 Items 의 {@code <색>_dye} 를 그대로 돌려준다(12-17).
 */
class DyeItem {

    public static DyeItem byColor(DyeColor color) {
        return org.domi.furnace.compat.nms.NmsItemFields.dyeItem(color);
    }
}

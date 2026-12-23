package net.minecraft.world.item;

/** 갑옷. */
class ArmorItem {

    /** 바닐라: 재질의 방어력·강도·밀림 저항을 그 부위에 거는 속성 값(식별자 {@code armor.<부위>}). */
    public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers() {
        return org.domi.furnace.compat.nms.NmsArmorModifiers.of(this);
    }
}

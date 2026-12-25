package net.minecraft.world.item;

/** 아이템을 쓰는 모습(1.21.3, 옛 UseAnim). */
enum ItemUseAnimation {
    /** 바닐라 저장 이름 — 상수마다 소문자 이름과 같다. */
    public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}

package net.minecraft.world.item.component;

/** 모델 값 넷(Mojang 이름 shim — 바닐라 1.21.4 레코드와 같은 모양). */
record CustomModelData {
    public static final CustomModelData EMPTY = new CustomModelData(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of());
}
